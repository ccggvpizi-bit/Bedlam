package dev.bedlam.raids;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import static dev.bedlam.raids.CarrierParts.PARTS;

final class Kurogane {
    static final BlockPos CORE = new BlockPos(0,-4,-12);
    static final BlockPos HELM = new BlockPos(9,7,-9);
    static final BlockPos BREAKER = new BlockPos(4,-4,-9);
    static final BlockPos HOLD = new BlockPos(-5,-5,-16);
    record Jet(BlockPos pos, Direction exhaust, String model) {}
    static final List<Jet> LEGACY = jets();
    static final List<Jet> JETS = extended();
    static final BlockPos ENGINEERING = new BlockPos(11,7,-9);
    static final BlockPos SERVER = new BlockPos(10,-5,16);
    static final BlockPos REPAIR = new BlockPos(-10,-5,-37);
    static final BlockPos PUMP = new BlockPos(12,7,-14);
    private static List<Jet> extended() {
        var list = new ArrayList<Jet>();
        for (int s : new int[]{-1,1}) {
            for (int x : new int[]{5,11}) list.add(new Jet(new BlockPos(s*x,-4,-57),Direction.NORTH,"h900"));
            list.add(new Jet(new BlockPos(s*8,-4,52),Direction.SOUTH,"rev30"));
            for(int z : new int[]{-39,-15,15,37}) {
                list.add(new Jet(new BlockPos(s*10,-8,z),Direction.DOWN,"vt60"));
                list.add(new Jet(new BlockPos(s*17,-4,z),s<0?Direction.WEST:Direction.EAST,"m12"));
            }
        }
        return List.copyOf(list);
    }
    private final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();

    private static List<Jet> jets() {
        var list = new ArrayList<Jet>();
        for (int side : new int[]{-1,1}) {
            for (int x : new int[]{5,9}) list.add(new Jet(new BlockPos(side*x,-5,-43),Direction.NORTH,"h900"));
            list.add(new Jet(new BlockPos(side*8,-5,36),Direction.SOUTH,"rev30"));
            for (int z : new int[]{-27,-10,10,27}) {
                list.add(new Jet(new BlockPos(side*10,-9,z),Direction.DOWN,"vt60"));
                list.add(new Jet(new BlockPos(side*14,-5,z),side < 0 ? Direction.WEST : Direction.EAST,"m12"));
            }
        }
        return List.copyOf(list);
    }

    private void put(int x,int y,int z,String part) {
        blocks.put(new BlockPos(x,y,z),PARTS.get(part).defaultBlockState());
    }

    private void line(int x,int y,int z,int endX,int endY,int endZ,String part) {
        // Pipe and vent endpoints can run backwards on any axis.
        for (int i = Math.min(x,endX); i <= Math.max(x,endX); i++) {
            for (int j = Math.min(y,endY); j <= Math.max(y,endY); j++) {
                for (int k = Math.min(z,endZ); k <= Math.max(z,endZ); k++) {
                    put(i,j,k,part);
                }
            }
        }
    }

    Map<BlockPos,BlockState> build() {
        BlockState lift = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("aeronautics:levitite"))
                .orElseThrow().defaultBlockState();
        for (int z=-57; z<=60; z++) {
            int width = 19 - Math.max(0,z-37)/3 - Math.max(0,-z-43)/4;
            for (int x=-width; x<=width; x++) {
                int a = Math.abs(x);
                if (z>22 && a<3) continue;
                put(x,0,z, (a==6 && z%6!=0) || a==width-1 ? "stripe":"deck");
                put(x,-1,z,a==width && z%8==0 ? "beacon":"armor");
                if (a>width-2 || z>52) continue;
                int edge=width-2;
                if (a==edge || z==-57 || z==52 || (a==3 && z>22)) {
                    line(x,-6,z,x,-2,z,"armor");
                    if (Math.floorMod(z,9)>=2 && Math.floorMod(z,9)<=6) line(x,-4,z,x,-3,z,"window");
                    if (a==edge && z%9!=0) put(x,-2,z,"stripe");
                }
                put(x,-6,z,"deck");
                if (a>=4 && a<=edge-1) {
                    blocks.put(new BlockPos(x,-7,z),lift);
                    blocks.put(new BlockPos(x,-8,z),lift);
                    put(x,-9,z,"armor");
                }
                if (a>=8 && a<edge && z<32 && z>-57) {
                    blocks.put(new BlockPos(x,-1,z),lift);
                    put(x,-2,z,"armor");
                }
            }
            if (z>=-48 && z<=8) {
                line(-5,5,z,5,5,z,"deck");
                for (int s : new int[]{-1,1}) {
                    put(s*5,5,z,"stripe");
                    if (z%5==0) line(s*5,1,z,s*5,4,z,"armor");
                    if (z%4==0) put(s*4,5,z,"beacon");
                }
            }
        }
        // Island with a walk-in bridge, lights and antennae.
        for(int y=1;y<=10;y++) for(int z=-25;z<=-7;z++) for(int x=6;x<=13;x++) {
            if (y==6 || y==10 || x==6 || x==13 || z==-25 || z==-7)
                put(x,y,z,y==8 || y==9 ? "window": y==5 ? "stripe":"armor");
        }
        line(8,11,-20,8,14,-20,"vent");
        put(8,14,-20,"beacon");
        line(11,11,-16,11,13,-16,"armor");
        line(7,12,-16,12,12,-16,"vent");
        for (int y=7;y<=8;y++) blocks.remove(new BlockPos(6,y,-10));
        face(5,6,-10,"steps",Direction.EAST);
        for (int z=-40;z<=0;z+=11) {
            put(-12,1,z,"interceptor");
        }
        // Stairs from lower machinery deck to flight deck and from there to the upper runway.
        for(int i=0;i<6;i++){
            int z=5+i;
            for(int x=-3;x<=-2;x++){
                for(int y=i-5;y<=0;y++)blocks.remove(new BlockPos(x,y,z));
                face(x,i-5,z,"steps",Direction.SOUTH);
                if(i>0)put(x,i-6,z,"armor");
            }
            put(-1,i-5,z,"trim");
            if(i<5)put(-1,i-4,z,"window");
        }
        for(int i=1;i<=5;i++){
            for(int x=0;x<=1;x++){
                if(i>1)put(x,i-1,13-i,"armor");
                face(x,i,13-i,"steps",Direction.NORTH);
            }
            put(2,i,13-i,"trim");
            put(2,i+1,13-i,"window");
        }
        put(2,2,12,"ops");
        for(int x=-2;x<=2;x++) for(int y=-2;y<=2;y++) for(int z=-2;z<=2;z++) {
            if(Math.max(Math.abs(x),Math.max(Math.abs(y),Math.abs(z)))==2)
                put(x,y-4,z-12,"shield");
        }
        blocks.remove(CORE.offset(0,0,2));
        put(0,-4,-12,"r9");
        for(int s:new int[]{-1,1})for(int t:new int[]{-1,1}){
            line(s*3,-5,-12+3*t,s*3,-2,-12+3*t,"vent");
            put(s*3,-4,-12+3*t,"plasma");
            line(s*3,-2,-12+3*t,s*3,0,-12+3*t,"armor");
            put(s*3,-2,-12+3*t,"lamp");
        }
        line(-3,-1,-15,3,-1,-9,"armor");
        line(-2,-1,-14,2,-1,-10,"window");
        line(-2,0,-14,2,0,-10,"window");
        put(9,7,-9,"helm");
        put(4,-4,-9,"breaker");
        put(4,-5,-9,"armor");
        put(-5,-5,-16,"cargo");
        for (int s : new int[]{-1,1}) {
            put(s*4,-5,0,"gyro");
            for (int z=-32;z<=20;z+=8) {
                put(s*6,-2,z,"beacon");
                
            }
        }
        line(0,-5,-12,0,-7,-12,"pipe");
        interior();
        line(0,-7,-56,0,-7,22,"pipe");
        for(Jet jet:JETS) {
            BlockPos pos=jet.pos();
            int x=pos.getX(), z=pos.getZ();
            int branch=Math.min(z,22);
            if(z==-57) branch=-55;
            cowl(jet);
            line(0,-7,branch,x,-7,branch,"pipe");
            line(x,-7,branch,x,-7,z,"pipe");
            line(x,-7,z,x,pos.getY(),z,"pipe");
            blocks.put(pos,PARTS.get(jet.model()).defaultBlockState()
                    .setValue(BlockStateProperties.FACING,jet.exhaust()));
            // The nozzle must vent directly into open space.

            for(int i=1;i<=4;i++) blocks.remove(pos.relative(jet.exhaust(),i));
        }
        // Keep the lift banks inside a closed plating envelope.
        var plates=new java.util.HashSet<BlockPos>();
        for(var e:blocks.entrySet())if(e.getValue()==lift)
            for(var side:Direction.values()){
                var q=e.getKey().relative(side,1);
                if(!blocks.containsKey(q))plates.add(q);
            }
        for(var q:plates)put(q.getX(),q.getY(),q.getZ(),"armor");
        return blocks;
    }

    private void cowl(Jet jet) {
        Direction d=jet.exhaust();
        int depth=d==Direction.NORTH?3:d==Direction.DOWN?1:2;
        for(int i=0;i<=depth;i++) for(int a=-2;a<=2;a++) for(int b=-2;b<=2;b++){
            BlockPos p=jet.pos().relative(d,i).offset(d.getStepX()==0?a:0,d==Direction.DOWN?0:b,
                    d==Direction.DOWN?b:d.getStepX()!=0?a:0);
            int radius=a*a+b*b;
            if(radius>5 || radius==0) continue;
            if(radius<4 && i>0) { blocks.remove(p); continue; }
            put(p.getX(),p.getY(),p.getZ(),radius<4?"vent":i==depth?"rim":i==1?"stripe":"vent");
        }
    }

    private void face(int x,int y,int z,String part,Direction facing){
        blocks.put(new BlockPos(x,y,z),PARTS.get(part).defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING,facing));
    }

    private void interior() {
        for(int s:new int[]{-1,1}) {
            Direction inward=s<0?Direction.EAST:Direction.WEST;
            // Each compartment opens into the spine through a two-wide colour-coded portal.
            for(int z=-55;z<=22;z++){
                if(z>=-17&&z<=-6)continue;
                int x=s*4;
                line(x,-5,z,x,-2,z,"armor");
                if(z%5==0)line(x,-4,z,x,-3,z,"window");
                if(z%4==0 && !(s<0 && z==8))put(s*2,-2,z,"lamp");
                put(s*3,-6,z,"trim");
            }
            put(4*s,-5,0,"gyro");
            for(int z:new int[]{-45,-30,-17,-5,5,20,34,46}){
                int edge=17-Math.max(0,z-37)/3-Math.max(0,-z-43)/4;
                line(4*s,-5,z,(edge-1)*s,-2,z,"armor");
                if(z>22){
                    for(int i=6;i<=8;i++)for(int y=-5;y<=-3;y++)blocks.remove(new BlockPos(i*s,y,z));
                    put(7*s,-2,z,"bay");
                }else {
                    if(s>0 || z!=5)line(3*s,-5,z,3*s,-2,z,"stripe");
                    line(1*s,-2,z,2*s,-2,z,"armor");
                }
            }
            int[] doors={-51,-39,-26,1,12,21};
            String[] ids={"bay","bay","fuel",s<0?"med":"bunk",s<0?"bunk":"data","bay"};
            for(int i=0;i<doors.length;i++){
                if(s<0&&i==1)continue;
                int z=doors[i];
                for(int j=0;j<2;j++){
                    for(int y=-5;y<=-3;y++)blocks.remove(new BlockPos(4*s,y,z+j));
                    put(4*s,-2,z+j,j==0?ids[i]:"lamp");
                    put(4*s,-6,z+j,"trim");
                }
            }
            for(int z=-52;z<=48;z+=4){
                put(8*s,-2,z,"lamp");
                if(z<35)put(12*s,-2,z,"lamp");
            }
            for(int z:new int[]{-43,-32,-28,-19,7,18,24,31,42,49}){
                for(int x=10;x<=11;x++)put(x*s,-5,z,"locker");
                if(z>22)put(9*s,-5,z,"cargo");
            }
            for(int z:new int[]{-24,-22,-20,-18})put(10*s,-5,z,"tank");
            for(int z:new int[]{-54,-48,26,29,37,40}){
                line(11*s,-5,z,12*s,-5,z,"cargo");
                put(12*s,-4,z,"cargo");
            }
            for(int z:new int[]{-15,-12}){
                face(10*s,-5,z,"console",inward);
                face(8*s,-5,z,"seat",s<0?Direction.WEST:Direction.EAST);
            }
            line(11*s,-5,-16,11*s,-2,-10,"armor");
            line(11*s,-4,-15,11*s,-3,-11,"window");
            put(3*s,-2,-17,"core");
            put(3*s,-2,-6,"core");
            // Circular gun emplacements.
            for(int z:new int[]{-48,18,33}) {
                line(10*s,1,z,14*s,1,z,"armor");
                put(12*s,2,z,"turret");
            }
        }
        // Repair bay accessible through the service duct under the port flight line.
        // Medical pods are two blocks long. Keep their second cell free.
        for(int z:new int[]{-4,-1,2})for(int x:new int[]{-12,-9,9,12})
            put(x,-5,z,"bed");
        for(int z:new int[]{8,11,15}){
            put(-9,-5,z,"bed");
            for(int x:new int[]{7,13,15})put(x,-5,z,"rack");
        }
        for(int z:new int[]{-41,-35})put(-9,-5,z,"rack");
        for(int z:new int[]{-40,-35,-25,-10,0,10,26,38}){
            if(z>=-17&&z<=-6)continue;
            for(int x=-2;x<=2;x++)if(z<=20)put(x,-2,z,x==0?"lamp":"armor");
        }
        for(int z=-42;z<=-7;z++){
            line(-15,-4,z,-13,-4,z,"vent");
            line(-15,-3,z,-15,-2,z,"armor");
            line(-13,-3,z,-13,-2,z,"armor");
            put(-14,-2,z,z%5==0?"lamp":"vent");
            blocks.remove(new BlockPos(-14,-3,z));
        }
        for(int z:new int[]{-37,-8}) {
            blocks.remove(new BlockPos(-13,-3,z));
            put(-12,-5,z,"vent");
            put(-12,-4,z,"vent");
            put(-11,-5,z,"deck");
            blocks.put(new BlockPos(-12,-2,z),Blocks.SPRUCE_TRAPDOOR.defaultBlockState()
                    .setValue(BlockStateProperties.HALF,net.minecraft.world.level.block.state.properties.Half.BOTTOM).setValue(BlockStateProperties.OPEN,true).setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH));
        }
        face(-10,-5,-37,"repair",Direction.SOUTH);
        face(10,-5,16,"server",Direction.NORTH);
        face(9,7,-9,"helm",Direction.NORTH);
        face(11,7,-9,"engineering",Direction.NORTH);
        face(12,7,-14,"pump",Direction.WEST);
        for(int x:new int[]{7,8,10,12})face(x,7,-8,"console",Direction.NORTH);
        for(int x:new int[]{9,11})face(x,7,-10,"seat",Direction.SOUTH);
        for(int z:new int[]{-22,-18,-14}){
            face(7,7,z,"console",Direction.EAST);
            face(8,7,z,"seat",Direction.WEST);
            if(z!=-14)face(12,7,z,"console",Direction.WEST);
            put(10,9,z,"lamp");
        }
        put(10,7,-18,"map");
        for(int z=-23;z<=-11;z++){
            put(9,6,z,"trim");
            if(z%3==0)put(8,9,z,"lamp");
        }
        put(6,9,-10,"ops");
        put(7,7,-24,"rack");
        put(12,7,-24,"rack");
        // Close exposed belly manifold between levitite banks.
        for(int z=-56;z<=22;z++){
            line(-3,-8,z,3,-8,z,"armor");
            for(int s:new int[]{-1,1})put(3*s,-7,z,"armor");
        }
        for(int z:new int[]{-55,-39,-15,15,22})line(-17,-8,z,17,-8,z,"armor");
        for(int z=-55;z<=22;z++) if(z%6==0) line(-2,-9,z,2,-9,z,"vent");
        // Shielded conduits overhanging the armour at the ends of the ship.
        for(Jet j:JETS) {
            int x=j.pos().getX(),z=j.pos().getZ();
            if(j.exhaust()!=Direction.DOWN) {
                for(int k=Math.min(z,22);k<=z;k++) {
                    put(x,-8,k,"armor");
                    put(x-1,-7,k,"armor");
                    put(x+1,-7,k,"armor");
                }
                line(x,-8,z,x,-5,z,"armor");
            }
        }
    }
}
