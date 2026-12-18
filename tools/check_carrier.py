"""Offline shape and resource checks. No Minecraft runtime or launcher."""
from pathlib import Path
import tempfile, subprocess, os
root=Path(__file__).resolve().parents[1]
tools=root/'tools'
s=(root/'src/main/java/dev/bedlam/raids/Kurogane.java').read_text('utf8')
s='import java.util.*;\n'+s[s.index('final class Kurogane'):]+(tools/'CarrierCheck.inc').read_text('utf8')
s=s.replace('PARTS.get(part).defaultBlockState()','new BlockState(part)').replace('PARTS.get(jet.model()).defaultBlockState()','new BlockState(jet.model())').replace('Blocks.CHEST.defaultBlockState()','new BlockState("cargo")').replace('BlockStateProperties.FACING','null')
s=s[:s.index('BlockState lift =')]+'BlockState lift = new BlockState("lift");\n        '+s[s.index('for (int z=-57;'):]
s=s[:s.index('Blocks.SPRUCE')]+'new BlockState("trap"));'+s[s.index('Direction.NORTH));',s.index('Blocks.SPRUCE'))+len('Direction.NORTH));'):]
s=s.replace("BlockStateProperties.HORIZONTAL_FACING","null")
s=s[:s.index('var block=switch(id)')]+'blocks.put(new BlockPos(x,-5,z),new BlockState(id));'+s[s.index('    }',s.index('blocks.put(new BlockPos(x,-5,z),block.defaultBlockState()')):]
s+='\n'+(tools.parent/'src/main/java/dev/bedlam/raids/OutpostRules.java').read_text('utf8').split(';',1)[1]
# Execute the actual placement loops against the generated hull, substituting only item payloads.
import re
source=(root/'src/main/java/dev/bedlam/raids/CarrierLogistics.java').read_text('utf8')
loops=source[source.index('        stock(l,a,9,24,'):source.index('        for(int i=0;i<4;i++){',source.index('static void supply'))]
loops=re.sub(r'stock\(l,a,(-?\d+),(-?\d+),[^;]+;',r'checkBin(b,\1,-5,\2,true);',loops)
loops=re.sub(r'fill\(l,a,(-?\w+),(-?\d+),(-?\w+(?:[+-]4)?),[^;]+;',r'checkBin(b,\1,\2,\3,false);',loops)
s=s.replace('var b=new Kurogane().build();','var b=new Kurogane().build();\n'+loops)
s=s.replace('class Check {','''class Check {
 static void checkBin(Map<BlockPos,BlockState> b,int x,int y,int z,boolean store){
    var pos=new BlockPos(x,y,z);
    if(!b.containsKey(pos)||(store?!b.get(pos).name().equals("stores"):
       !List.of("gunwall","prosthesis","cooler","toolbox","emergency","cross","stove").contains(b.get(pos).name())))
        throw new Error("Stock destination "+pos+" "+b.get(pos));
 }
''')
bin=Path(os.environ['JAVA_HOME'])/'bin'
with tempfile.TemporaryDirectory() as tmp:
    path=Path(tmp)/'Kurogane.java'
    path.write_text(s,'utf8')
    subprocess.run([bin/'javac','-encoding','UTF-8',path],check=True)
    subprocess.run([bin/'java','-Xmx32m','-cp',tmp,'Check'],check=True)
import zipfile,json
p=root/'build/libs/bedlam-world-core-1.39.0-neoforge.jar'
with zipfile.ZipFile(p) as z:
 ns=z.namelist()
 assert 'fabric.mod.json' not in ns
 assert not any(b'net/fabricmc/' in z.read(n) for n in ns if n.endswith('.class'))
 assert z.testzip()==None and len(ns)==len(set(ns))
 assert b'1.39.0-neoforge' in z.read('META-INF/neoforge.mods.toml')
 models=0
 for n in ns:
  if 'kuro_' in n and n.endswith('.json'):
   d=json.loads(z.read(n).decode('utf-8-sig'))
   if 'models/block/' in n:
    models+=1
    for v in d.get('textures',{}).values():
     if v.startswith('bedlam:'):assert 'assets/bedlam/textures/'+v[7:]+'.png' in ns,(v,n)
    for b in d.get('elements',[]):
     assert all(-16<=i<j<=32 for i,j in zip(b['from'],b['to'])),(b,n)
     for f in b['faces'].values():assert f['texture'][1:] in d['textures']
   if 'blockstates/' in n:
    for v in d['variants'].values():assert 'assets/bedlam/models/'+v['model'][7:]+'.json' in ns
 assert models==81
 print('CRC, version, models OK',models,p.stat().st_size)

 import re
 java=(root/'src/main/java/dev/bedlam/raids/CarrierParts.java').read_text('utf8')
 names=set(re.findall(r'"([a-z0-9_]+)"',java.split('for (String name : new String[]{',1)[1].split('}',1)[0]))
 assert len(names)==models
 for name in names:
  for folder in ('blockstates','models/item','models/block'):
   assert 'assets/bedlam/'+folder+'/kuro_'+name+'.json' in ns,name
  assert 'data/bedlam/loot_table/blocks/kuro_'+name+'.json' in ns,name
 for jet in ('h900','m12','rev30','vt60'):
  recipe=json.loads(z.read('data/bedlam/recipe/kuro_'+jet+'.json').decode('utf-8-sig'))
  assert recipe['type']=='create:sequenced_assembly' and recipe['loops']==10 and len(recipe['sequence'])==6
 print('Registration list, item and loot files, four assembly recipes OK')
