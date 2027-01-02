package com.slimegod.client.web;

import com.mojang.blaze3d.vertex.PoseStack;
import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.entity.WebLineEntity;
import com.slimegod.network.CablePayload;
import com.slimegod.skill.SlimeSkill;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** Colocar y quitar cables con el guante, andar sobre ellos y treparlos. */
@EventBusSubscriber(modid = SlimeGodMod.MOD_ID, value = Dist.CLIENT)
public final class CableClient {
    private static final double RANGE = 64.0D;
    /** Mas cerca que esto, el clic derecho recupera el cable; mas lejos, la telababa se engancha a el. */
    private static final double TAKE_REACH = 6.0D;

    /** Punto de un cable bajo la mira. */
    record Aim(WebLineEntity cable, double f, Vec3 point, double distance) {}

    /** Primer extremo ya elegido, a la espera del segundo. */
    private static Vec3 first;
    private static WebLineEntity firstCable;
    private static float firstF;
    private static Entity firstMob;
    private static long firstStart;

    private static int riding = -1;
    private static int timer;
    private static WebLineEntity climbing;
    /** Altura a lo largo del cable (0 a 1) mientras se trepa. */
    private static double climbF;
    private static Vec3 side = Vec3.ZERO;
    private static int cooldown;
    /** Se pulso Salto mientras rebotaba: lanzar cuando el cable vuelva a subir. */
    private static boolean wantsBoost;
    private static boolean wasJump;

    private CableClient() {}

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        WebLineEntity.clientTicks++;
    }

    private static List<WebLineEntity> nearby(Player player, double range) {
        return player.level().getEntitiesOfClass(WebLineEntity.class, player.getBoundingBox().inflate(range),
                c -> !c.isDying() && !c.isTether());
    }

    static void cancel() {
        first = null;
        firstCable = null;
        firstMob = null;
    }

    static Aim aim(Player player, Vec3 eye, Vec3 look, double range) {
        Aim best = null;
        // Los cables se buscan por su punto medio: hay que mirar lejos aunque el alcance sea corto.
        for (WebLineEntity cable : nearby(player, 48.0D)) {
            int samples = Math.max(2, (int) Math.ceil(cable.a().distanceTo(cable.b()) / 0.2D));
            for (int i = 0; i <= samples; i++) {
                double f = i / (double) samples;
                Vec3 point = cable.point(f, 0.0F);
                Vec3 to = point.subtract(eye);
                double along = to.dot(look);
                if (along > 0.0D && along < (best == null ? range : best.distance())
                        && to.subtract(look.scale(along)).length() < (along < 3.0D ? 0.45D : 0.3D)) {
                    best = new Aim(cable, f, point, along);
                }
            }
        }
        return best;
    }

    private static boolean isTied(Player player, Entity mob) {
        return !player.level().getEntitiesOfClass(WebLineEntity.class, player.getBoundingBox().inflate(48.0D),
                c -> !c.isDying() && c.tied() == mob).isEmpty();
    }

    /** Clic derecho con el guante. Devuelve true si era cosa de los cables (y no hay que lanzar telababa). */
    static boolean use(LocalPlayer player, SlimeGodEntity glove) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        if (!player.isShiftKeyDown() || !glove.hasSkill(SlimeSkill.WEB_CABLE)) {
            cancel();
            Vec3 reach = eye.add(look.scale(6.0D));
            EntityHitResult tied = ProjectileUtil.getEntityHitResult(player, eye, reach,
                    new AABB(eye, reach).inflate(1.0D), e -> e instanceof Mob && isTied(player, e), 36.0D);
            if (tied != null) {
                send(CablePayload.UNTIE, tied.getEntity().getId(), -1, Vec3.ZERO, Vec3.ZERO, -1, 0.0F, -1, 0.0F);
                player.swing(InteractionHand.MAIN_HAND);
                return true;
            }
            Aim close = aim(player, eye, look, TAKE_REACH);
            if (close == null) {
                return false;
            }
            send(CablePayload.REMOVE, close.cable().getId(), -1, Vec3.ZERO, Vec3.ZERO, -1, 0.0F, -1, 0.0F);
            player.swing(InteractionHand.MAIN_HAND);
            return true;
        }
        player.swing(InteractionHand.MAIN_HAND);
        HitResult block = player.pick(RANGE, 1.0F, false);
        boolean hitBlock = block.getType() == HitResult.Type.BLOCK;
        double limit = hitBlock ? eye.distanceTo(block.getLocation()) : RANGE;
        Aim cable = aim(player, eye, look, limit);
        if (cable != null) {
            limit = cable.distance();
        }
        // Llevando un mob atado a la mano, este clic lo engancha.
        if (!player.level().getEntitiesOfClass(WebLineEntity.class, player.getBoundingBox().inflate(72.0D),
                c -> !c.isDying() && c.getHolderEntityId() == player.getId()).isEmpty()) {
            cancel();
            if (cable != null || hitBlock) {
                send(CablePayload.FIX, glove.getId(), -1, Vec3.ZERO,
                        cable != null ? cable.point() : block.getLocation(), -1, 0.0F,
                        cable != null ? cable.cable().getId() : -1, cable != null ? (float) cable.f() : 0.0F);
            }
            return true;
        }
        boolean hasFirst = first != null || firstCable != null;
        Vec3 end = eye.add(look.scale(limit));
        EntityHitResult entity = hasFirst ? null : ProjectileUtil.getEntityHitResult(player, eye, end,
                new AABB(eye, end).inflate(1.0D),
                e -> e instanceof Mob && !(e instanceof SlimeGodEntity) && e.isAlive(), limit * limit);
        if (entity != null) {
            cancel();
            send(CablePayload.LASSO, glove.getId(), entity.getEntity().getId(), Vec3.ZERO, Vec3.ZERO,
                    -1, 0.0F, -1, 0.0F);
        } else if (cable == null && !hitBlock) {
            cancel();
        } else if (!hasFirst) {
            if (cable != null) {
                firstCable = cable.cable();
                firstF = (float) cable.f();
            } else {
                first = block.getLocation();
            }
            firstStart = WebLineEntity.clientTicks;
        } else {
            Vec3 a = firstPoint(0.0F);
            if (a != null) {
                Vec3 b = cable != null ? cable.point() : block.getLocation();
                send(CablePayload.PLACE, glove.getId(), firstMob != null ? firstMob.getId() : -1, a, b,
                        firstCable != null ? firstCable.getId() : -1, firstF,
                        cable != null ? cable.cable().getId() : -1, cable != null ? (float) cable.f() : 0.0F);
            }
            cancel();
        }
        return true;
    }

    private static Vec3 firstPoint(float partialTicks) {
        if (firstMob != null) {
            return firstMob.isAlive() ? WebLineEntity.chest(firstMob) : null;
        }
        if (firstCable != null) {
            return firstCable.isRemoved() || firstCable.isDying() ? null : firstCable.point(firstF, partialTicks);
        }
        return first;
    }

    private static void send(int action, int id, int extra, Vec3 a, Vec3 b, int parentA, float fa,
                             int parentB, float fb) {
        PacketDistributor.sendToServer(new CablePayload(action, id, extra, (float) a.x, (float) a.y, (float) a.z,
                (float) b.x, (float) b.y, (float) b.z, parentA, fa, parentB, fb));
    }

    private static void touch(WebLineEntity cable, double f, float depth) {
        send(CablePayload.TOUCH, cable.getId(), -1, new Vec3(depth, 0.0D, 0.0D), Vec3.ZERO, -1, (float) f, -1, 0.0F);
    }

    /** Dibuja la telababa que ya sale del primer punto y sigue pegada a tu mano. */
    static boolean renderPending(PoseStack pose, MultiBufferSource buffer, Vec3 camera, int color, int light,
                                 float partialTicks) {
        LocalPlayer player = Minecraft.getInstance().player;
        Vec3 a = player == null ? null : firstPoint(partialTicks);
        if (a == null) {
            cancel();
            return false;
        }
        Vec3 hand = GloveRender.handPosition(player, partialTicks);
        float extend = Math.min(1.0F, (WebLineEntity.clientTicks - firstStart + partialTicks) / 4.0F);
        CableRender.strand(pose, buffer, color, hand.subtract(camera), hand.lerp(a, extend).subtract(camera), 1,
                1.6F, light);
        CableRender.blob(pose, buffer, color, hand.lerp(a, extend).subtract(camera), extend >= 1.0F ? 5.0F : 3.0F,
                light);
        return true;
    }

    // ------------------------------------------------------------------ andar y trepar

    /** Cable empinado al que este jugador esta agarrado (lo usan la fisica y la animacion). */
    static WebLineEntity steepNear(Player player) {
        Vec3 chest = player.position().add(0.0D, 1.1D, 0.0D);
        for (WebLineEntity cable : nearby(player, 48.0D)) {
            if (cable.slope() <= WebLineEntity.WALKABLE_DEGREES) {
                continue;
            }
            Vec3 a = cable.a();
            Vec3 d = cable.b().subtract(a);
            double f = Math.max(0.0D, Math.min(1.0D, chest.subtract(a).dot(d) / d.lengthSqr()));
            if (cable.point(f, 0.0F).distanceTo(chest) < 0.85D) {
                return cable;
            }
        }
        return null;
    }

    private static double project(WebLineEntity cable, Vec3 p) {
        Vec3 a = cable.a();
        Vec3 d = cable.b().subtract(a);
        return Math.max(0.0D, Math.min(1.0D, p.subtract(a).dot(d) / d.lengthSqr()));
    }

    /** Antes de que el juego envie la posicion al servidor: apoyarse, chocar o trepar. */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!(event.getEntity() instanceof LocalPlayer player) || player != mc.player) {
            return;
        }
        boolean jump = mc.options.keyJump.isDown();
        boolean jumpPressed = jump && !wasJump;
        wasJump = jump;
        if (cooldown > 0) {
            cooldown--;
        }
        if (player.isSpectator() || player.getAbilities().flying || player.isPassenger() || player.isFallFlying()
                || WebClient.isAttached()) {
            riding = -1;
            climbing = null;
            return;
        }
        Vec3 previous = new Vec3(player.xo, player.yo, player.zo);
        double speed = previous.y - player.getY();
        // Trampolin: pulsando Salto mientras rebota, el cable te lanza al volver a subir.
        if (riding >= 0 && player.level().getEntity(riding) instanceof WebLineEntity bouncing
                && bouncing.bounceBoost() > 0.0D) {
            double age = bouncing.bounceAge();
            double half = bouncing.bounceHalf();
            if (age >= 0.0D && age < half * 1.6D) {
                wantsBoost |= jump;
                Vec3 v = player.getDeltaMovement();
                if (wantsBoost && age >= half - 1.0D) {
                    wantsBoost = false;
                    touch(bouncing, project(bouncing, player.position()), 0.0F);
                    player.setDeltaMovement(v.x * 1.4D, bouncing.bounceBoost(), v.z * 1.4D);
                    player.setOnGround(false);
                    player.resetFallDistance();
                    player.playSound(net.minecraft.sounds.SoundEvents.SLIME_BLOCK_BREAK, 1.0F, 1.2F);
                    riding = -1;
                    return;
                }
                if (age < half) {   // el salto normal no te despega antes de tiempo
                    player.setDeltaMovement(v.x, Math.min(0.0D, v.y), v.z);
                }
            } else {
                wantsBoost = false;
            }
        }
        if (climbing == null && cooldown == 0 && (!player.onGround() || player.input.up)) {
            WebLineEntity grab = steepNear(player);
            if (grab != null) {
                climbing = grab;
                double f = project(grab, player.position().add(0.0D, 1.1D, 0.0D));
                climbF = f;
                side = across(grab, player.position().add(0.0D, 1.1D, 0.0D).subtract(grab.point(f, 0.0F)),
                        Vec3.directionFromRotation(0.0F, player.getYRot()).scale(-1.0D));
                float depth = WebLineEntity.depthFor(speed, player.fallDistance);
                if (depth > 0.0F) {
                    grab.predictImpact((float) f, depth);
                }
                touch(grab, f, depth);
            }
        }
        if (climbing != null) {
            climb(player, jumpPressed);
            riding = -1;
            return;
        }
        int now = -1;
        float fall = player.fallDistance;
        for (WebLineEntity cable : nearby(player, 48.0D)) {
            boolean was = riding == cable.getId();
            double f = cable.collide(player, previous, was, true);
            if (f < 0.0D) {
                continue;
            }
            if (now >= 0) {
                continue;
            }
            now = cable.getId();
            float depth = was ? 0.0F : WebLineEntity.depthFor(speed, fall);
            if (depth > 0.0F) {
                cable.predictImpact((float) f, depth);
            }
            if (!was || ++timer % 5 == 0) {
                touch(cable, f, depth);
            }
            player.resetFallDistance();
        }   // se revisan todos: uno te sostiene y los demas siguen cortando el paso
        riding = now;
    }

    /** Distancia entre el cuerpo (puesto en "at") y el cable mas cercano que no sea el que se trepa. */
    private static double clearance(Player player, WebLineEntity own, Vec3 at) {
        double best = 10.0D;
        for (WebLineEntity other : nearby(player, 48.0D)) {
            if (other == own) {
                continue;
            }
            int samples = Math.max(2, (int) Math.ceil(other.a().distanceTo(other.b()) / 0.15D));
            for (int i = 0; i <= samples; i++) {
                Vec3 p = other.point(i / (double) samples, 0.0F);
                double y = Math.max(at.y + 0.1D, Math.min(at.y + 1.7D, p.y));
                best = Math.min(best, p.distanceTo(new Vec3(at.x, y, at.z)));
            }
        }
        return best;
    }

    /** Direccion del cable, siempre hacia arriba. */
    private static Vec3 upAlong(WebLineEntity cable) {
        Vec3 d = cable.b().subtract(cable.a()).normalize();
        return d.y < 0.0D ? d.scale(-1.0D) : d;
    }

    /** El lado del cable en el que esta el jugador: perpendicular al cable. */
    private static Vec3 across(WebLineEntity cable, Vec3 wanted, Vec3 fallback) {
        Vec3 axis = upAlong(cable);
        Vec3 out = wanted.subtract(axis.scale(wanted.dot(axis)));
        if (out.lengthSqr() < 1.0E-4D) {
            out = fallback.subtract(axis.scale(fallback.dot(axis)));
        }
        return out.lengthSqr() < 1.0E-4D ? new Vec3(1.0D, 0.0D, 0.0D) : out.normalize();
    }

    /** Agarrado al cable: W sube, S baja, A y D giran a su alrededor, Salto se lanza de espaldas. */
    private static void climb(LocalPlayer player, boolean jumpPressed) {
        WebLineEntity cable = climbing;
        if (cable.isRemoved() || cable.isDying() || cable.slope() <= WebLineEntity.WALKABLE_DEGREES) {
            climbing = null;
            return;
        }
        Vec3 away = new Vec3(side.x, 0.0D, side.z);
        away = away.lengthSqr() < 1.0E-4D ? Vec3.directionFromRotation(0.0F, player.getYRot()) : away.normalize();
        if (jumpPressed) {
            climbing = null;
            cooldown = 10;
            player.setDeltaMovement(away.x * 0.6D, 0.5D, away.z * 0.6D);
            return;
        }
        int turn = player.input.left ? -1 : player.input.right ? 1 : 0;
        Vec3 sideBefore = side;
        if (turn != 0) {
            Vec3 axis = upAlong(cable);
            double angle = turn * 0.13D;
            side = side.scale(Math.cos(angle)).add(axis.cross(side).scale(Math.sin(angle))).normalize();
        }
        double length = Math.max(0.5D, cable.a().distanceTo(cable.b()));
        int upwards = cable.b().y >= cable.a().y ? 1 : -1;
        int input = player.input.up ? 1 : player.input.down ? -1 : 0;
        double speed = 0.18D - 0.07D * (cable.slope() - WebLineEntity.WALKABLE_DEGREES) / 50.0D;
        double next = climbF + input * upwards * speed / length;
        if (next < 0.0D || next > 1.0D) {   // fin del cable: arriba da un salto para subirse
            climbing = null;
            cooldown = 10;
            if (input > 0) {
                player.setDeltaMovement(-away.x * 0.3D, 0.5D, -away.z * 0.3D);
            }
            return;
        }
        if (input < 0 && player.onGround()) {
            climbing = null;
            cooldown = 10;
            return;
        }
        // Se prueba a girar y avanzar; si otro cable lo impide, solo una de las dos cosas, o ninguna.
        Vec3 turned = side;
        double before = clearance(player, cable, player.position());
        double[][] options = {{1, next}, {0, next}, {1, climbF}};
        Vec3 target = null;
        for (double[] option : options) {
            Vec3 tried = option[0] == 1 ? turned : sideBefore;
            Vec3 spot = cable.point(option[1], 0.0F).add(tried.scale(0.35D)).add(0.0D, -1.1D, 0.0D);
            double room = clearance(player, cable, spot);
            if (room >= 0.3D || room >= before - 1.0E-3D) {
                side = tried;
                climbF = option[1];   // la altura se guarda: recalcularla hacia que subiera o bajara solo
                target = spot;
                break;
            }
        }
        if (target == null) {
            side = sideBefore;
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
            return;
        }
        player.move(MoverType.SELF, target.subtract(player.position()));
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        player.yBodyRot = (float) Math.toDegrees(Math.atan2(away.x, -away.z));   // de cara al cable
        if (++timer % 5 == 0) {
            touch(cable, next, 0.0F);
        }
    }
}
