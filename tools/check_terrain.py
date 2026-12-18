"""Offline audit of the pinned NeoForge binary and simulation of the actual callbacks."""
import json, os, re, subprocess, tempfile, zipfile
from pathlib import Path

root = Path(__file__).resolve().parents[1]
src = root/'src/main/java/dev/bedlam'
jdk = Path(os.environ['JAVA_HOME'])/'bin'
jar = root/'build/libs/bedlam-world-core-1.39.1-neoforge.jar'
code = """
class ModList {
 static boolean loaded;
 static ModList get(){return new ModList();}
 boolean isLoaded(String id){return loaded;}
}
class ServerLevel {}
class SubLevelContainer {
 static SubLevelContainer active;
 static SubLevelContainer getContainer(ServerLevel l){return active;}
 boolean inBounds(int x,int z){return x==731 && z==-52;}
}
class CallbackInfo { boolean cancelled; void cancel(){cancelled=true;} }
class ChunkEvent {
 record Load(Object getLevel, Pos getChunk){}
 static class Pos {int x,z; Pos(int x,int z){this.x=x;this.z=z;} Pos getPos(){return this;}}
}
"""
def strip(text):
    return re.sub(r'(?m)^(package |import |@Mixin|    @Inject).*$', '',text).replace(
        '@org.spongepowered.asm.mixin.injection.Coerce ', '').replace('private static void bedlam$', 'static void bedlam$')

code += strip((src/'StaticTerrain.java').read_text()).replace('public final class','final class').replace('dev.ryanhcode.sable.api.sublevel.', '')
ship = (src/'raids/SableRaidShips.java').read_text()
guard = next(line for line in ship.splitlines() if 'type != RaidShipType.ARASAKA' in line)
assert ship.index(guard)<ship.index('SubLevelAssemblyHelper.assembleBlocks(level, origin, placed.keySet()')
code += 'enum RaidShipType {ARASAKA, PIRATE, COURIER, OTHER} class Launch {static boolean allowed(RaidShipType type){'+guard+' return true;}}'
calls = []
with zipfile.ZipFile(jar) as z:
    config = 'bedlam_animations.mixins.json'
    assert config.encode() in z.read('META-INF/neoforge.mods.toml')
    mixins = json.loads(z.read(config))['mixins']
    classes = [n for n in z.namelist() if n.endswith('.class')]
    assert [n for n in classes if b'assembleBlocks' in z.read(n)] == ['dev/bedlam/raids/SableRaidShips.class']
    for target,idx,build in [('RuinedCityManager',1,'City'),('QuarryManager',3,'Quarry'),('WorldChaos',3,None)]:
        name = target+'TerrainMixin'
        assert name in mixins
        data = z.read('dev/bedlam/animations/mixin/'+name+'.class')
        assert b'StaticTerrain' in data
        dump = subprocess.check_output([jdk/'javap','-p','-classpath',jar,'dev.bedlam.world.'+target],text=True)
        listener = 'lambda$init$'+str(idx)
        assert listener.encode() in data and listener+'(net.neoforged.neoforge.event.level.ChunkEvent$Load);' in dump
        code += strip((src/'animations/mixin'/(name+'.java')).read_text())
        calls.append(name+'.bedlam$terrainOnly(new ChunkEvent.Load(level,pos),ci);')
        if build:
            method = 'build'+build+'Chunk'
            assert method.encode() in data and method+'(net.minecraft.server.level.ServerLevel, dev.bedlam.world.'+target+'$'+build+'Plan, int, int);' in dump
            calls.append(name+'.bedlam$checkDestination(level,null,pos.x,pos.z,ci);')
code += """
class Check {
 public static void main(String[] args){
  for(var t:RaidShipType.values())if(Launch.allowed(t)!=(t!=RaidShipType.OTHER))throw new AssertionError(t);
  var level=new ServerLevel();
  for(int mode=0;mode<4;mode++){
   ModList.loaded=mode!=0;
   SubLevelContainer.active=mode==1?null:new SubLevelContainer();
   var pos=new ChunkEvent.Pos(mode==2?730:731,-52);
   CallbackInfo ci;
"""
for call in calls:
    code += 'ci=new CallbackInfo();'+call+'if(ci.cancelled!=(mode==3))throw new AssertionError(mode);'
code += '}}}'
with tempfile.TemporaryDirectory() as tmp:
    path=Path(tmp)/'Check.java'
    path.write_text(code,'utf8')
    subprocess.run([jdk/'javac',path],check=True)
    subprocess.run([jdk/'java','-cp',tmp,'Check'],check=True)
print('Terrain callbacks OK: 5 targets x 4 simulated environments, one assembly site')
