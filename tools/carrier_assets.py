from pathlib import Path
import json,struct,zlib,math
base=Path(__file__).resolve().parents[1]/'src/main/resources'
a=base/'assets/bedlam'
names={"arms":"01 Арсенал","bio":"02 Бионика","food":"03 Снабжение","shop":"04 Ремонт","radio":"Связь","farm":"Гидропоника","mess":"Столовая","rest":"Отдых","gym":"Тренировка","air":"Ангар","sos":"Аварийный пост","link":"Узел связи","grow":"Управление поливом","service":"Техобслуживание звена","issue":"Выдача оружия","gunwall":"Стенд вооружения","prosthesis":"Стойка протезов","greens":"Гидропонная колонна","cooler":"Холодильник","table":"Обеденный стол","stove":"Кухонный модуль","berth":"Койка экипажа","sofa":"Диван","target":"Мишень","hoist":"Монтажный стенд","rail":"Направляющая","hatch":"Техлюк","cross":"Медицинский шкаф","toolbox":"Верстак механика","aerial":"Радиоантенна","screen":"Инфопанель","emergency":"Аварийный комплект","stores":"Ресурсы отсека","steps":"Палубный трап","cargo":"Склад запчастей","med":"Медблок","data":"Серверная","core":"Реакторный зал","bay":"Грузовой отсек","ops":"Рубка","fuel":"Цистерны","bunk":"Каюты","map":"Тактическая проекция","trim":"Световая дорожка","turret_head":"Поворотная башня","rim":"Кольцо сопла","plasma":"Ионная решётка","lamp":"Потолочный светильник","bed":"Медицинская капсула","locker":"Сейф экипажа","console":"Бортовой компьютер","rack":"Серверная стойка","tank":"Морская цистерна","seat":"Командное кресло","engineering":"Распределитель H₂","pump":"Океанический насос","server":"Сервер безопасности","repair":"Ремонтный узел Кинцуги","turret":"Башня Райдзин","interceptor":"Перехватчик"}
names.update(repair_sign='Управление ремонтом',security_sign='Сервер безопасности • DATA',bridge_sign='Мостик • OPS',override='Аварийный пульт',shutter='Бронешторка')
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
for n in ('override','link','grow','service','issue','helm','server','repair','pump','engineering','console','breaker'):
 if n in ('issue','service','link','grow'):
  accent=dict(issue='red',service='gold',link='ice',grow='mint')[n]
  for x in (0,14):box(x,2,1,x+2,5,14,accent)
  box(2,16,1,14,17,3,accent)
  if n=='link':
   for x in (1,14):box(x,16,1,x+.6,23,2,'steel')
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


font=dict(A='25755',B='65656',C='34443',D='65556',E='74647',F='74644',K='55655',L='44447',M='57755',N='57775',O='25552',P='65644',R='65655',S='34216',T='72222',U='55557',Y='55222')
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
for n in ('override','link','grow','service','issue','console','seat','engineering','pump','helm','repair','server','breaker','steps'):
 dump(a/f'blockstates/kuro_{n}.json',{'variants':{'facing='+f:{'model':'bedlam:block/kuro_'+n,'y':rot} for f,rot in [('south',0),('west',90),('north',180),('east',270)]}})

# Section-specific fixtures. All coordinates in sixteenths of a block.
tex('leaf',lambda x,y:(19+x%4*11,105+(x+y)%8*12,60,255))
tex('mint',lambda x,y:(88,250,176,255))
def plinth():
 box(0,0,0,16,2,16,'black')
 for x in (1,13):box(x,2,1,x+2,29,3,'steel')
 box(0,28,0,16,30,16,'steel');box(2,27,4,14,28,13,'white')
for n,accent in [('gunwall','red'),('prosthesis','ice')]:
 plinth()
 box(1,2,1,15,28,2,'black')
 for x in (2,13):box(x,3,2,x+1,27,3,accent)
 box(2,2,4,14,3,13,'steel')
 save(n)
plinth()
for h in (3,11,19):
 box(1,h,3,15,h+2,15,'white');box(2,h+2,4,14,h+2.4,14,'ice')
 for x in (3,7,11):
  box(x,h+2.4,6,x+2,h+7,9,'leaf');box(x-1,h+3,8,x+3,h+5,12,'mint')
 box(1,h+6.6,13,15,h+7,14,'mint')
save('greens')
for n in ('cooler','cross','emergency','stores'):
 h=16 if n=='stores' else 28
 box(1,0,1,15,h,15,'steel')
 for z in (0,15):
  box(2,2,z,14,h-2,z+1,'white' if n in ('cooler','cross') else 'black')
  if n in ('cross','emergency'):
   box(6,8,z-.08,10,20,z+1.08,'red')
   box(3,12,z-.16,13,16,z+1.16,'red')
  else:
   box(3,6,z-.1,13,8,z+1.1,'gold' if n=='stores' else 'ice')
   box(10,9,z-.2,12,h-3,z+1.2,'black')
 save(n)
for n in ('table','stove','toolbox'):
 box(1,0,1,15,2,15,'black')
 if n=='table':box(6,2,6,10,11,10,'steel')
 else:
  box(1,2,1,15,11,15,'steel')
  for y in (4,7):box(2,y,.7,14,y+1,15.3,'gold')
 box(0,11,0,16,13,16,'white' if n=='table' else 'black')
 if n=='stove':
  for x in (1,9):box(x,13,4,x+6,13.4,12,'red')
  box(2,13.4,5,6,17,11,'steel')
 elif n=='toolbox':
  box(2,13,2,14,20,4,'display');box(4,13,7,12,16,11,'gold')
 else:
  box(1,13,4,7,13.6,12,'steel');box(11,13,3,13,16,5,'red')
 save(n)
box(0,0,0,16,7,31,'steel');box(1,7,1,15,10,30,'black')
box(2,10,2,14,12,9,'white');box(1,10,14,15,11,29,'red')
save('berth')
box(0,0,0,16,5,15,'steel');box(0,5,1,16,16,5,'red');box(0,5,5,16,9,16,'black');save('sofa')
for n in ('target','screen'):
 box(1,0,2,15,2,14,'steel');box(6,2,6,10,13,10,'black')
 box(0,13,5,16,27,11,'steel')
 if n=='screen':
  box(.4,14,4.7,15.6,26,11.3,'display');box(2,27,6,14,28,10,'red')
 else:
  for i,t in enumerate(('white','red','black','gold')):
   box(1+i*2,13.5+i*2,4.8-.2*i,15-i*2,26.5-i*2,11.2+.2*i,t)
 save(n)
plinth()
for x in (3,10):
 box(x,20,7,x+3,28,10,'gold');box(x,16,7,x+3,20,10,'black')
box(4,8,5,12,16,12,'steel');box(5,9,4,11,15,13,'ice')
save('hoist')
for n in ('rail','hatch'):
 box(0,0,0,16,15.95,16,'steel')
 if n=='rail':
  for z in (2,11):box(0,15,z,16,16,z+3,'gold')
 else:
  box(1,15,1,15,16,15,'black')
  for z in (3,7,11):box(2,16, z,14,16.2,z+1,'gold')
 save(n)
box(1,0,1,15,4,15,'steel');box(7,4,7,9,28,9,'black')
for y in (9,16,23):
 box(1,y,6,15,y+1,10,'steel');box(3,y+1,7,13,y+1.5,9,'ice')
box(6,28,6,10,30,10,'red');save('aerial')
# Hang the route panels below the ceiling. Text on both faces.
font.update(I='72227',H='55755',G='34753',Y='55222',V='55552',X='55255')
colors={'arms':(255,60,54),'bio':(171,127,255),'food':(250,174,90),'shop':(255,219,47),'radio':(95,192,255),'farm':(88,245,129),'mess':(255,179,93),'rest':(214,157,255),'gym':(255,123,74),'air':(255,211,45),'sos':(255,51,47),'med':(53,250,184),'data':(98,184,255),'core':(255,71,55),'bay':(255,186,53),'ops':(255,62,81),'fuel':(85,218,250),'bunk':(202,146,255)}
for n,color in colors.items():
 label={'radio':'COM'}.get(n,n).upper()
 def legend(x,y):
  i=x-(17-4*len(label))
  lit=(0<=i<len(label)*8 and 10<=y<20 and int(font[label[i//8]][(y-10)//2])&(4>>((i%8)//2)))
  if lit or y in (2,3,28) or (21<=y<=26 and abs(x-15)==y-21):return (*color,255)
  return 7,14,24,255
 tex(n,legend)
 box(2,12,7,14,16,9,'steel')
 box(0,2,6,16,12,10,'black')
 box(.2,2.2,5.9,15.8,11.8,10.1,n)
 save(n)

for n in colors:
 dump(a/f'blockstates/kuro_{n}.json',{'variants':{'facing='+f:{'model':'bedlam:block/kuro_'+n,'y':rot} for f,rot in [('south',0),('west',90),('north',180),('east',270)]}})

for n,words,accent in [('repair_sign',('REPAIR','CONTROL'),(255,215,48)),('security_sign',('SECURITY','SERVER'),(70,200,255)),('bridge_sign',('OPS','BRIDGE'),(255,70,78))]:
 def letters(x,y):
  word=words[y//16]
  col=x-(16-2*len(word))
  row=(y%16-3)//2
  if y in (0,31) or (0<=col<4*len(word) and col%4<3 and 0<=row<5 and int(font[word[col//4]][row])&(4>>(col%4))):return (*accent,255)
  return (7,14,24,255)
 tex(n,letters)
 box(6,13,7,10,16,9,'steel')
 box(0,2,6,16,13,10,n)
 save(n)
 dump(a/f'blockstates/kuro_{n}.json',{'variants':{'facing='+f:{'model':'bedlam:block/kuro_'+n,'y':rot} for f,rot in [('south',0),('west',90),('north',180),('east',270)]}})
box(5,0,0,11,16,16,'black')
for y in (0,4,8,12):box(4,y,0,12,y+3,16,'red' if y==8 else 'steel')
save('shutter')
dump(a/'models/block/shutter_clear.json',{'textures':{'particle':'bedlam:block/k2_steel'},'elements':[]})
dump(a/'blockstates/kuro_shutter.json',{'variants':{'open=true':{'model':'bedlam:block/shutter_clear'},'open=false':{'model':'bedlam:block/kuro_shutter'}}})
