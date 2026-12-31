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
    private static final double TAKE_REACH = 4.5D;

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
    private static Vec3 side = Vec3.ZERO;
    private static int cooldown;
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
        for (WebLineEntity cable : nearby(player, Math.min(range, 48.0D))) {
            int samples = Math.max(2, (int) Math.ceil(cable.a().distanceTo(cable.b()) / 0.2D));
            for (int i = 0; i <= samples; i++) {
                double f = i / (double) samples;
                Vec3 point = cable.point(f, 0.0F);
                Vec3 to = point.subtract(eye);
                double along = to.dot(look);
                if (along > 0.0D && along < (best == null ? range : best.distance())
                        && to.subtract(look.scale(along)).length() < 0.3D) {
                    best = new Aim(cable, f, point, along);
                }
            }
        }
        return best;
    }

    /** Clic derecho con el guante. Devuelve true si era cosa de los cables (y no hay que lanzar telababa). */
    static boolean use(LocalPlayer player, SlimeGodEntity glove) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        if (!player.isShiftKeyDown() || !glove.hasSkill(SlimeSkill.WEB_CABLE)) {
            cancel();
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
        boolean hasFirst = first != null || firstCable != null || firstMob != null;
        Vec3 end = eye.add(look.scale(limit));
        EntityHitResult entity = hasFirst ? null : ProjectileUtil.getEntityHitResult(player, eye, end,
                new AABB(eye, end).inflate(1.0D),
                e -> e instanceof Mob && !(e instanceof SlimeGodEntity) && e.isAlive(), limit * limit);
        if (entity != null) {
            firstMob = entity.getEntity();
            firstStart = WebLineEntity.clientTicks;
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
        if (climbing == null && cooldown == 0 && (!player.onGround() || player.input.up)) {
            WebLineEntity grab = steepNear(player);
            if (grab != null) {
                climbing = grab;
                Vec3 out = player.position().subtract(grab.point(project(grab, player.position().add(0, 1.1D, 0)), 0));
                out = new Vec3(out.x, 0.0D, out.z);
                side = out.lengthSqr() < 1.0E-4D
                        ? Vec3.directionFromRotation(0.0F, player.getYRot()).scale(-1.0D) : out.normalize();
                float depth = WebLineEntity.depthFor(speed, player.fallDistance);
                double f = project(grab, player.position().add(0.0D, 1.1D, 0.0D));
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
            now = cable.getId();
            float depth = was ? 0.0F : WebLineEntity.depthFor(speed, fall);
            if (depth > 0.0F) {
                cable.predictImpact((float) f, depth);
            }
            if (!was || ++timer % 5 == 0) {
                touch(cable, f, depth);
            }
            player.resetFallDistance();
            break;
        }
        riding = now;
    }

    /** Agarrado al cable: W sube, S baja, Salto se suelta. */
    private static void climb(LocalPlayer player, boolean jumpPressed) {
        WebLineEntity cable = climbing;
        if (cable.isRemoved() || cable.isDying() || cable.slope() <= WebLineEntity.WALKABLE_DEGREES) {
            climbing = null;
            return;
        }
        if (jumpPressed) {
            climbing = null;
            cooldown = 10;
            player.setDeltaMovement(side.x * 0.2D, 0.42D, side.z * 0.2D);
            return;
        }
        double f = project(cable, player.position().add(0.0D, 1.1D, 0.0D));
        double length = Math.max(0.5D, cable.a().distanceTo(cable.b()));
        int upwards = cable.b().y >= cable.a().y ? 1 : -1;
        int input = player.input.up ? 1 : player.input.down ? -1 : 0;
        double speed = 0.18D - 0.07D * (cable.slope() - WebLineEntity.WALKABLE_DEGREES) / 50.0D;
        double next = f + input * upwards * speed / length;
        if (next < 0.0D || next > 1.0D) {   // fin del cable: arriba da un salto para subirse
            climbing = null;
            cooldown = 10;
            if (input > 0) {
                player.setDeltaMovement(-side.x * 0.3D, 0.5D, -side.z * 0.3D);
            }
            return;
        }
        if (input < 0 && player.onGround()) {
            climbing = null;
            cooldown = 10;
            return;
        }
        Vec3 target = cable.point(next, 0.0F).add(side.scale(0.35D)).add(0.0D, -1.1D, 0.0D);
        player.move(MoverType.SELF, target.subtract(player.position()));
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        player.yBodyRot = (float) Math.toDegrees(Math.atan2(side.x, -side.z));   // de cara al cable
        if (++timer % 5 == 0) {
            touch(cable, next, 0.0F);
        }
    }
}
