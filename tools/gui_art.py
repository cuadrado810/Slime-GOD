from PIL import Image, ImageDraw, ImageFilter, ImageChops
import random
random.seed(7)
OUT='src/main/resources/assets/slimegod/textures/gui/'
def mask(size): return Image.new('L',size,0)
def grow(m,n):
    for _ in range(n): m=m.filter(ImageFilter.MaxFilter(3))
    return m
def shrink(m,n):
    for _ in range(n): m=m.filter(ImageFilter.MinFilter(3))
    return m
def grad(size,top,bot,y0,y1):
    im=Image.new('RGBA',size); d=ImageDraw.Draw(im)
    for y in range(size[1]):
        t=min(1,max(0,(y-y0)/(y1-y0)))
        d.line([(0,y),(size[0],y)],fill=tuple(int(a+(b-a)*t) for a,b in zip(top,bot)))
    return im
def paint(canvas,m,fill):
    layer=fill.copy(); layer.putalpha(ImageChops.multiply(fill.getchannel('A'),m)); canvas.alpha_composite(layer)
def solid(size,c): return Image.new('RGBA',size,c)
def jelly(canvas,m,top,bot,y0,y1,glow=True,border=3):
    s=canvas.size
    if glow:
        g=grow(m,3).filter(ImageFilter.GaussianBlur(3))
        paint(canvas,ImageChops.subtract(g,m),solid(s,(90,220,255,80)))
    paint(canvas,m,grad(s,(105,205,240,255),(65,170,230,255),y0,y1))   # borde
    inner=shrink(m,border)
    paint(canvas,inner,grad(s,top,bot,y0,y1))
    rim=ImageChops.subtract(inner,shrink(inner,6).filter(ImageFilter.GaussianBlur(3)))
    paint(canvas,ImageChops.multiply(rim,inner),solid(s,(90,180,245,90)))   # luz interior
def blob(d,x0,y0,x1,y1,r=8):
    d.rounded_rectangle([x0+P,y0+P,x1+P,y1+P],r,fill=255)
def sq(d,x,y,w,h,o=None):
    o=P if o is None else o; d.rounded_rectangle([x+o,y+o,x+o+w-1,y+o+h-1],2,fill=255)
def spark(im,x,y,r=4):
    d=ImageDraw.Draw(im); c=(150,240,255,255)
    d.rectangle([x-1,y-r,x,y+r],fill=c); d.rectangle([x-r,y-1,x+r-1,y],fill=c)
    d.rectangle([x-1,y-1,x,y],fill=(255,255,255,255))

# ---- fondo 320x200
P=16; S=(320+2*P,200+2*P); c=Image.new('RGBA',S)
m=mask(S); d=ImageDraw.Draw(m); blob(d,16,52,303,190,12)
# bultos irregulares del borde
for x,y,w,h in [(10,66,12,34),(12,112,8,22),(8,150,14,30),(14,178,16,14),(30,186,34,10),(70,188,20,6),(120,188,60,5),(226,187,30,7),(268,182,34,14),(298,160,12,24),(300,110,8,26),(296,68,16,30),(282,49,20,10),(262,50,24,6),(20,49,26,10)]:
    sq(d,x,y,w,h)
jelly(c,m,(40,108,205,240),(22,66,160,240),50+P,192+P)
n=mask(S); d=ImageDraw.Draw(n); blob(d,72,24,258,62,9); sq(d,254,34,8,18); sq(d,120,22,26,5); sq(d,200,21,34,6)
jelly(c,n,(36,100,205,255),(16,56,140,255),24+P,62+P,glow=False,border=2)
# gotas
for x,y,w,h in [(6,40,13,9),(14,50,8,8),(2,58,7,7),(58,10,8,8),(266,30,8,11),(272,45,11,8),(286,38,6,6),(296,52,10,12),(308,66,8,8),(288,40,5,5)]:
    k=mask(S); sq(ImageDraw.Draw(k),x,y,w,h); jelly(c,k,(120,225,255,255),(60,180,250,255),y+P,y+h+P,border=1)
    ImageDraw.Draw(c).rectangle([x+P+2,y+P+2,x+P+3,y+P+3],fill=(235,255,255,255))
# reflejos
d=ImageDraw.Draw(c)
for r in [(26,57,54,59),(22,62,25,80),(268,57,290,59),(294,62,296,70),(98,28,132,29),(22,182,25,186)]:
    d.rectangle([v+P for v in r],fill=(190,230,250,150))
spark(c,92+P,34+P,5); spark(c,278+P,66+P,3); spark(c,160+P,66+P,2)
c.save(OUT+'menu.png')

# ---- botones 132x52 (normal arriba, resaltado abajo)
b=Image.new('RGBA',(132,104))
for i,(t,bt) in enumerate([((22,62,150,255),(30,84,190,255)),((40,100,205,255),(60,140,240,255))]):
    s=(132,52); im=Image.new('RGBA',s); m=mask(s); d=ImageDraw.Draw(m); d.rounded_rectangle([1,1,130,50],8,fill=255); sq(d,0,14,4,16,0); sq(d,128,26,4,14,0)
    jelly(im,m,t,bt,0,52,glow=False,border=2)
    ImageDraw.Draw(im).rectangle([8,5,30,6],fill=(190,245,255,200))
    spark(im,11,13,3); spark(im,120,40,2)
    b.paste(im,(0,52*i))
b.save(OUT+'button.png')

# ---- iconos 32x32 en fila: barras, estrella, paleta, engranaje, lapiz
ic=Image.new('RGBA',(160,32))
def icon(i,shape,top,bot,extra=None):
    s=(32,32); m=mask(s); shape(ImageDraw.Draw(m)); im=Image.new('RGBA',s)
    paint(im,grow(m,2),solid(s,(10,30,90,255))); paint(im,m,grad(s,top,bot,3,29))
    hl=ImageChops.subtract(m,ImageChops.offset(m,2,2)); paint(im,ImageChops.multiply(hl,m),solid(s,(255,255,255,150)))
    if extra: extra(ImageDraw.Draw(im))
    ic.paste(im,(32*i,0))
icon(0,lambda d:[d.rectangle(r,fill=255) for r in [(3,18,9,28),(12,11,18,28),(21,3,28,28)]],(150,240,255,255),(40,160,240,255))
icon(1,lambda d:d.polygon([(16,2),(20,11),(29,12),(23,19),(26,29),(16,24),(6,29),(9,19),(3,12),(12,11)],fill=255),(160,245,255,255),(40,160,240,255))
def pal(d):
    d.ellipse([2,3,29,28],fill=255); d.ellipse([19,17,33,29],fill=0)
def dots(d):
    for x,y,col in [(12,6,(40,110,235)),(21,11,(160,55,100)),(6,13,(40,110,235)),(11,21,(35,150,140))]:
        d.rectangle([x,y,x+4,y+4],fill=col+(255,))
icon(2,pal,(255,220,100,255),(225,160,50,255),dots)
def gear(d):
    for r in [(13,2,18,29),(2,13,29,18)]: d.rectangle(r,fill=255)
    for p in [[(5,8),(8,5),(27,24),(24,27)],[(24,5),(27,8),(8,27),(5,24)]]: d.polygon(p,fill=255)
    d.ellipse([6,6,25,25],fill=255); d.ellipse([11,11,20,20],fill=0)
icon(3,gear,(240,248,255,255),(165,190,240,255))
def pen(d): d.polygon([(4,28),(6,20),(22,4),(28,10),(12,26)],fill=255)
def tip(d):
    d.polygon([(4,28),(6,20),(12,26)],fill=(240,220,190,255)); d.polygon([(4,28),(5,24),(8,27)],fill=(40,30,30,255))
    d.polygon([(19,7),(22,4),(28,10),(25,13)],fill=(220,120,90,255))
icon(4,pen,(255,230,90,255),(240,180,30,255),tip)
ic.save(OUT+'icons.png')

# vista previa
p=Image.new('RGBA',S,(110,140,170,255)); p.alpha_composite(Image.open(OUT+'menu.png').crop((P,P,P+320,P+200)))
bt=Image.open(OUT+'button.png'); f=ImageDraw.Draw(p)
for k,(x,y,t) in enumerate([(24,72,'Estadisticas'),(164,72,'Habilidades'),(24,130,'Personalizacion'),(164,130,'Ajustes')]):
    p.alpha_composite(bt.crop((0,0,132,52)),(x,y)); p.alpha_composite(ic.crop((32*k,0,32*k+32,32)),(x+8,y+10)); f.text((x+43,y+21),t,fill=(220,245,255,255))
p.alpha_composite(ic.crop((128,0,160,32)).resize((24,24),0),(228,31))
p.resize((960,600),0).save('/tmp/prev.png')

# ---- fondo de la pantalla de personalizacion (mismo tamano que menu.png)
c=Image.new('RGBA',S)
m=mask(S); d=ImageDraw.Draw(m); blob(d,8,16,311,195,12)
for x,y,w,h in [(3,30,10,44),(4,100,8,40),(2,160,10,28),(20,192,40,7),(120,193,70,5),(250,192,48,7),(307,150,9,34),(308,60,8,46),(270,12,34,8),(16,11,30,8)]: sq(d,x,y,w,h)
jelly(c,m,(48,118,215,245),(30,90,190,245),16+P,195+P)
def box(x0,y0,x1,y1,top=(24,58,130,255),bot=(18,46,112,255),b=2):
    k=mask(S); blob(ImageDraw.Draw(k),x0,y0,x1,y1,5); jelly(c,k,top,bot,y0+P,y1+P,glow=False,border=b)
box(82,3,237,27,(34,96,195,255),(18,58,140,255))   # titulo
box(15,31,141,137); box(145,46,305,137); box(15,140,305,190)
d=ImageDraw.Draw(c)
d.ellipse([34+P,112+P,122+P,128+P],fill=(48,104,190,255))
for x,y in [(30,52),(126,56)]: spark(c,x+P,y+P,5)
c.save(OUT+'custom.png')

# ---- habilidades: fondo y dibujo de "Asimilacion de espada"
c=Image.new('RGBA',S)
m=mask(S); d=ImageDraw.Draw(m); blob(d,8,16,311,195,12)
for x,y,w,h in [(3,40,10,30),(4,110,8,46),(20,192,44,7),(130,193,60,5),(252,192,46,7),(307,44,9,40),(308,128,8,36),(268,12,30,8),(20,11,36,8)]: sq(d,x,y,w,h)
jelly(c,m,(48,118,215,245),(30,90,190,245),16+P,195+P)
box(82,3,237,27,(34,96,195,255),(18,58,140,255))
c.save(OUT+'skills.png')
a=Image.new('RGBA',(48,28)); d=ImageDraw.Draw(a)
rows={5:(19,28),6:(16,31),7:(14,33),8:(13,34),9:(12,35),10:(11,36),11:(11,36),12:(10,37),13:(10,37),14:(9,38),15:(9,38),16:(8,39),17:(8,39),18:(7,40),19:(7,40),20:(6,41),21:(6,41),22:(6,41),23:(7,40),24:(9,38)}
def jellyc(y): t=(y-5)/19; return (int(135-75*t),int(215-85*t),255,255)
d.rectangle([8,25,39,26],fill=(30,90,180,150))
for y,(x0,x1) in rows.items(): d.line([(x0,y),(x1,y)],fill=jellyc(y))
SWORD=["..........ooo",".........ollo","........ollmo",".......ollmo.","......ollmo..",".oo..ollmo...",".ogoollmo....","..ogolmo.....","...ogmo......","...omgo......","..omooggo....","ooo...ooo....","oo..........."]
COL={'o':(55,35,20),'l':(200,150,95),'m':(150,100,60),'g':(105,75,48)}
for j,row in enumerate(SWORD):
    for i,ch in enumerate(row):
        x,y=21+i,10+j
        if ch in COL and y in rows:
            base=jellyc(y); k=0.22 if x<31 else 0.34   # cuanto la tapa la gelatina
            d.point((x,y),fill=tuple(int(c*(1-k)+b*k) for c,b in zip(COL[ch],base[:3]))+(255,))
# borde, velo por delante de la hoja y brillos
for y,(x0,x1) in rows.items():
    d.point((x0,y),fill=(205,245,255,255)); d.point((x1,y),fill=(205,245,255,255))
d.line([(19,5),(28,5)],fill=(215,248,255,255)); d.line([(9,24),(38,24)],fill=(150,225,255,255))
for p in [(27,19),(28,18),(29,17),(30,16),(26,14),(33,13)]: d.point(p,fill=(190,235,255,255))
d.rectangle([16,13,17,17],fill=(18,35,100,255)); d.rectangle([24,13,25,17],fill=(18,35,100,255))
d.line([(14,10),(19,7)],fill=(240,253,255,255),width=2); d.point((13,13),fill=(240,253,255,255))
for x,y in [(3,9),(43,7),(45,18),(2,19)]: d.rectangle([x,y,x+1,y+1],fill=(150,230,255,255))
a.resize((96,56),0).save(OUT+'skill_sword.png')
a=Image.new('RGBA',(48,28)); d=ImageDraw.Draw(a)
rows={5:(19,28),6:(16,31),7:(14,33),8:(13,34),9:(12,35),10:(11,36),11:(11,36),12:(10,37),13:(10,37),14:(9,38),15:(9,38),16:(8,39),17:(8,39),18:(7,40),19:(7,40),20:(6,41),21:(6,41),22:(6,41),23:(7,40),24:(9,38)}
def jellyc(y): t=(y-5)/19; return (int(135-75*t),int(215-85*t),255,255)
d.rectangle([8,25,39,26],fill=(30,90,180,150))
for y,(x0,x1) in rows.items(): d.line([(x0,y),(x1,y)],fill=jellyc(y))
HELMET=["....ooooo....","..oollllloo..",".olllllllllo.","ollllllllllmo","ollmmmmmmmmmo","ommoooooooomo","ommo.....ommo","ooo.......ooo"]
COL={'o':(60,60,75),'l':(245,245,250),'m':(175,175,190)}
for j,row in enumerate(HELMET):
    for i,ch in enumerate(row):
        x,y=18+i,6+j
        if ch in COL and y in rows:
            base=jellyc(y)
            d.point((x,y),fill=tuple(int(c*0.75+b*0.25) for c,b in zip(COL[ch],base[:3]))+(255,))
# borde, velo por delante de la hoja y brillos
for y,(x0,x1) in rows.items():
    d.point((x0,y),fill=(205,245,255,255)); d.point((x1,y),fill=(205,245,255,255))
d.line([(19,5),(28,5)],fill=(215,248,255,255)); d.line([(9,24),(38,24)],fill=(150,225,255,255))
d.rectangle([16,15,17,19],fill=(18,35,100,255)); d.rectangle([24,15,25,19],fill=(18,35,100,255))
d.line([(14,10),(19,7)],fill=(240,253,255,255),width=2); d.point((13,13),fill=(240,253,255,255))
for x,y in [(3,9),(43,7),(45,18),(2,19)]: d.rectangle([x,y,x+1,y+1],fill=(150,230,255,255))
a.resize((96,56),0).save(OUT+'skill_helmet.png')

# ---- lanza telababa: mano con el guante de slime lanzando el cable
a=Image.new('RGBA',(48,28)); d=ImageDraw.Draw(a)
for i in range(16):                                    # cable hacia la esquina
    x,y=22+i*1.5,15-i*0.85
    d.rectangle([x,y,x+1,y+1],fill=(150,230,255,255) if i%2 else (100,190,250,255))
d.rectangle([43,0,47,3],fill=(190,240,255,255)); d.rectangle([45,4,46,6],fill=(150,230,255,255))
d.polygon([(0,27),(0,20),(8,15),(13,22),(8,27)],fill=(224,172,140,255))   # brazo
random.seed(3)
for x in range(8,24,2):
    for y in range(11,25,2):
        if ((x-16)/8.5)**2+((y-18)/7.0)**2<=1.0:
            c=random.choice([(105,205,255),(80,170,245),(140,225,255),(90,190,235)])
            d.rectangle([x,y,x+1,y+1],fill=c+(255,))
d.rectangle([14,15,15,18],fill=(18,35,100,255)); d.rectangle([19,14,20,17],fill=(18,35,100,255))
for x,y in [(27,20),(6,8),(33,22),(17,6)]: d.rectangle([x,y,x+1,y+1],fill=(150,230,255,255))
a.resize((96,56),0).save(OUT+'skill_web.png')

# ---- cable de telababa: dos paredes unidas, con alguien encima
a=Image.new('RGBA',(48,28)); d=ImageDraw.Draw(a)
for x0 in (0,40): d.rectangle([x0,10,x0+7,27],fill=(120,130,150,255)); d.rectangle([x0,10,x0+7,11],fill=(160,170,190,255))
pts=[(x,13+round(5*(1-((x-23.5)/16)**2))) for x in range(7,41)]
for x,y in pts: d.rectangle([x,y,x,y+1],fill=(120,215,255,255) if x%5 else (190,240,255,255))
for cx in (7,40):
    for dx,dy in [(-2,-2),(2,-2),(-2,2),(2,2),(0,0),(1,0),(0,1),(1,1)]: d.point((cx+dx,13+dy),fill=(160,230,255,255))
d.rectangle([21,6,26,11],fill=(235,190,150,255)); d.rectangle([21,11,26,15],fill=(200,70,70,255))
d.rectangle([21,15,22,17],fill=(50,60,110,255)); d.rectangle([25,15,26,17],fill=(50,60,110,255))
d.point((22,8),fill=(20,30,60,255)); d.point((25,8),fill=(20,30,60,255))
a.resize((96,56),0).save(OUT+'skill_cable.png')
