from pathlib import Path
import json,struct,zlib,math
base=Path(__file__).resolve().parents[1]/'src/main/resources'
a=base/'assets/bedlam'
names={"steps":"Палубный трап","cargo":"Склад запчастей","med":"Медблок","data":"Серверная","core":"Реакторный зал","bay":"Грузовой отсек","ops":"Рубка","fuel":"Цистерны","bunk":"Каюты","map":"Тактическая проекция","trim":"Световая дорожка","turret_head":"Поворотная башня","rim":"Кольцо сопла","plasma":"Ионная решётка","lamp":"Потолочный светильник","bed":"Медицинская капсула","locker":"Сейф экипажа","console":"Бортовой компьютер","rack":"Серверная стойка","tank":"Морская цистерна","seat":"Командное кресло","engineering":"Распределитель H₂","pump":"Океанический насос","server":"Сервер безопасности","repair":"Ремонтный узел Кинцуги","turret":"Башня Райдзин","interceptor":"Перехватчик"}
def dump(p,v):p.write_text(json.dumps(v,ensure_ascii=False,indent=2)+'\n','utf8')
lang=a/'lang/ru_ru.json'
d=json.loads(lang.read_text('utf-8-sig'))
d['entity.bedlam.interceptor']='Перехватчик Арасаки'
d['entity.bedlam.bridge_seat']='Кресло мостика'
d['item.bedlam.captain_card']='Арасака • Карта капитана'
for n,v in names.items():
 d['block.bedlam.kuro_'+n]='Арасака • '+v
 dump(a/f'blockstates/kuro_{n}.json',{'variants':{'':{'model':'bedlam:block/kuro_'+n}}})
 dump(a/f'models/item/kuro_{n}.json',{'parent':'bedlam:block/kuro_'+n})
 loot=base/'data/bedlam/loot_table/blocks'
 (loot/f'kuro_{n}.json').write_text((loot/'kuro_armor.json').read_text('utf-8-sig').replace('kuro_armor','kuro_'+n),'utf8')
dump(lang,d)
def chunk(t,data):
 return struct.pack('>I',len(data))+t+data+struct.pack('>I',zlib.crc32(t+data))
def tex(n,fn):
 raw=b''.join(b'\0'+b''.join(bytes(fn(x,y)) for x in range(32)) for y in range(32))
 (a/f'textures/block/k2_{n}.png').write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',32,32,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw))+chunk(b'IEND',b''))
def panel(x,y):
 b=min(x,y,31-x,31-y)
 v=10 if b==0 else 76 if b==1 else 112 if x in (3,28) and y in (3,28) else 25 if y in (6,25) and 7<=x<=24 else 39+(7*x+13*y)%5
 return v,v+4,v+11,255
tex('steel',panel)
tex('glass',lambda x,y: panel(x,y) if min(x,y,31-x,31-y)<2 else (74,179,210,90 if (x+y)%23<3 else 37))
tex('display',lambda x,y:(255,48,57,255) if y<5 or x==2 else (112,247,255,255) if (x<15 and y%4==0 and x<6+(y*3)%10) or (x>=17 and abs(math.hypot(x-23,y-17)-6)<0.8) or y==28 else (6,25+y,44+y,255))
tex('card',lambda x,y:(0,0,0,0) if y<6 or y>25 else (231,35,48,255) if y<10 or x+y in (39,40,44) else (245,183,66,255) if x in range(4,11) and y in range(14,20) else panel(x,y))
dump(a/'models/item/captain_card.json',{'parent':'minecraft:item/generated','textures':{'layer0':'bedlam:block/k2_card'}})
for n,c in dict(red=(192,18,33),ice=(86,230,255),white=(209,228,237),black=(12,15,23),gold=(242,149,44)).items():
 tex(n,lambda x,y:tuple(max(0,v-(x+y)%6) for v in c)+(255,))
def box(x,y,z,X,Y,Z,t):
 e.append({'from':[x,y,z],'to':[X,Y,Z],'faces':{f:{'texture':'#'+t,'uv':[0,0,16,16]} for f in 'north south west east up down'.split()}})
def save(n):
 ts={f['texture'][1:] for b in e for f in b['faces'].values()}
 m={'textures':{k:'bedlam:block/k2_'+k for k in sorted(ts)},'elements':e.copy(),'parent':'minecraft:block/block'}
 m['textures']['particle']='bedlam:block/k2_steel'
 if 'glass' in ts:m['render_type']='minecraft:translucent'
 dump(a/f'models/block/kuro_{n}.json',m)
 e.clear()
e=[]
for n,t in [('armor','steel'),('window','glass'),('plasma','ice'),('rim','black')]:
 box(0,0,0,16,16,16,t)
 if n in ('plasma','rim'):
  for i in range(2,16,5):box(i,-.1,-.1,i+1,16.1,16.1,'steel')
 save(n)
for n in ('h900','m12','rev30','vt60'):
 box(0,0,6,16,16,16,'black')
 for i in range(16):
  x=round(8+6.6*math.cos(i*math.pi/8),2);y=round(8+6.6*math.sin(i*math.pi/8),2)
  box(x-1,y-1,0,x+1,y+1,7,'steel' if i%4 else 'red')
  box(2+x*.65,2+y*.65,3,3.6+x*.65,3.6+y*.65,6,'ice' if n!='rev30' else 'gold')
 box(6,6,1,10,10,6,'white')
 save(n)
for n in ('helm','server','repair','pump','engineering','console','breaker'):
 box(1,0,2,15,2,14,'black');box(5,2,4,11,5,10,'steel');box(5,2,1,11,7,3,'steel')
 box(0,7,0,16,16,3,'black');box(1,8,3,15,15,3.3,'display')
 box(0,5,4,16,7,15,'steel');box(1,7,6,12,7.3,14,'display');box(13,7,11,15,8,14,'red')
 save(n)
for n in ('shield','r9','pipe','tank'):
 if n=='shield':
  box(0,0,0,16,16,16,'glass')
  for x in (0,15):box(x,0,0,x+1,16,16,'steel')
 else:
  h=30 if n=='tank' else 16
  box(3,0,3,13,h,13,'ice' if n!='pipe' else 'black')
  for y in (0,h-2,h//2):box(1,y,1,15,y+2,15,'steel' if y!=h//2 else 'red')
  for x in (1,13):
   for z in (1,13):box(x,0,z,x+2,h,z+2,'black')
 save(n)
box(0,13,0,16,16,16,'steel');box(1,12,2,15,13,14,'white')
for x in (2,7,12):box(x,11,1,x+1,14,15,'black')
save('lamp')
for n in ('rack','locker'):
 box(0,0,0,16,30,16,'steel')
 for j in range(2,29,4):
  box(1,j,-.2,15,j+3,16.2,'black')
  for x in (2,12):box(x,j+1,-.4,x+2,j+2,16.4,'red' if j%3 else 'ice')
 save(n)
box(1,0,1,15,6,30,'steel');box(2,6,2,14,8,29,'white');box(3,8,2,13,10,8,'ice')
for z in (1,24):box(0,0,z,16,9,z+2,'red')
save('bed')
box(5,0,5,11,6,11,'steel');box(1,6,2,15,9,15,'black');box(1,9,1,15,21,4,'steel')
for x in (0,14):box(x,8,5,x+2,12,15,'red')
save('seat')
box(-4,4,-3,20,13,19,'steel');box(1,13,0,15,16,12,'black')
for x in (-2,12):
 box(x,7,12,x+6,12,30,'black');box(x-1,6,26,x+7,13,29,'steel');box(x+1,8,30,x+5,11,31,'gold')
box(4,10,19,12,12,20,'red');save('turret_head')
box(-6,0,-6,22,4,22,'black');save('turret')
box(4.05,3,-14,11.95,9,24,'steel');box(6,4,24,10,7,32,'black');box(5,9,5,11,12,16,'glass')
for x in (-15,12):
 box(x,5,-12,x+19,7,0,'black');box(x+4,5.1,0,x+15,6.9,6,'steel');tip=x if x<0 else x+17;box(tip+.15,7,-12,tip+1.85,10,-1,'red')
for x in (-2,13):
 box(x,0,-10,x+5,10,7,'steel');box(x+1,2,-11,x+4,8,-10,'ice');box(x+.25,10,-10,x+1.85,17,-4,'red')
save('interceptor')


# Deck legends are painted on all four sides so they read from both passageways.
font=dict(A='25755',B='65656',C='34443',D='65556',E='74647',F='74644',K='55655',L='44447',M='57755',N='57775',O='25552',P='65644',R='65655',S='34216',T='72222',U='55557',Y='55222')
for n,color in dict(med=(53,250,184),data=(98,184,255),core=(255,71,55),bay=(255,186,53),ops=(255,62,81),fuel=(85,218,250),bunk=(202,146,255)).items():
 def pixel(x,y):
  if y in (3,4,27,28):return (*color,255)
  i=x-(17-4*len(n))
  if 0<=i<len(n)*8 and 11<=y<21 and int(font[n[i//8].upper()][(y-11)//2])&(4>>((i%8)//2)):
   return (*color,255)
  return (10,16,24,255)
 tex(n,pixel)
 box(0,0,0,16,16,16,n);save(n)
box(0,0,0,16,16,16,'steel');box(6,15.95,0,10,16.02,16,'ice');save('trim')
box(0,0,0,16,8,16,'steel');box(0,8,8,16,16,16,'steel')
for h,z in [(7,0),(15,8)]:
 box(.5,h,z-.04,15.5,h+.75,z+.1,'gold')
save('steps')
box(.5,.2,.5,15.5,15.8,15.5,'black');box(0,1,0,16,6,16,'steel');box(0,10,0,16,15,16,'steel')
for x in (2,12):box(x,.1,-.12,x+2,15.9,16.12,'red')
for z in (-.15,15.75):box(5,7,z,11,9,z+.4,'gold')
save('cargo')
box(2,0,2,14,10,14,'black');box(-3,10,-3,19,12,19,'steel');box(-2,12,-2,18,12.4,18,'display')
for x in (3,10):box(x,16,0,x+3,17,17,'ice')
box(1,16,3,15,17.2,9,'ice');box(7,17,4,10,20,7,'glass');save('map')
for n in ('console','seat','engineering','pump','helm','repair','server','breaker','steps'):
 dump(a/f'blockstates/kuro_{n}.json',{'variants':{'facing='+f:{'model':'bedlam:block/kuro_'+n,'y':rot} for f,rot in [('south',0),('west',90),('north',180),('east',270)]}})
