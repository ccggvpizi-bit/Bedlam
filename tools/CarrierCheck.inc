record BlockState(String name, Direction facing) {
 BlockState(String name){this(name,null);}
 BlockState setValue(Object a,Direction b){return new BlockState(name,b);}
}
enum Direction { NORTH,SOUTH,EAST,WEST,UP,DOWN; int getStepX(){return this==EAST?1:this==WEST?-1:0;} }
record BlockPos(int getX,int getY,int getZ) {
 BlockPos offset(int x,int y,int z){return new BlockPos(getX+x,getY+y,getZ+z);}
 BlockPos relative(Direction d,int n){return switch(d){
 case NORTH->offset(0,0,-n);case SOUTH->offset(0,0,n);case WEST->offset(-n,0,0);
 case EAST->offset(n,0,0);case UP->offset(0,n,0);case DOWN->offset(0,-n,0);};}

}
class Check {
 public static void main(String[] args) {
 int seeds=2,water=3000,wheat=0,progress=0;
 for(int sec=0;sec<720;sec++){
    var cycle=OutpostRules.advance(progress,seeds>0,water,true);
    progress=cycle.seconds();
    if(cycle.harvest()){seeds--;water-=OutpostRules.WATER;wheat++;}
    if(sec==178 && wheat!=0)throw new Error("Early harvest");
 }
 if(seeds!=0||wheat!=2||water!=1000||OutpostRules.advance(179,true,999,true).harvest()
    ||OutpostRules.advance(179,true,1000,false).seconds()!=179)throw new Error("Production");
 for(int mask=0;mask<32;mask++){
    if(OutpostRules.request((mask&1)!=0,(mask&2)!=0,(mask&4)!=0,(mask&8)!=0,(mask&16)!=0)!=(mask==28))
        throw new Error("Radio");
 }
 if(OutpostRules.validTouch(5,4,0,1)||OutpostRules.validTouch(5,5,0,0)||OutpostRules.validTouch(5,5,3,3)
     ||!OutpostRules.validTouch(5,5,2,3)||OutpostRules.repaired(30,true,true)!=32
     ||OutpostRules.repaired(12,true,false)!=12||OutpostRules.repaired(12,false,true)!=12)throw new Error("Panel");
 System.out.println("Growth, radio, repair and touch rules OK");
 var b=new Kurogane().build();
 for(var e:Map.of("gunwall",4,"prosthesis",4,"cooler",4,"stove",1,"cross",1,"toolbox",7,"emergency",7).entrySet())
    if(b.values().stream().filter(v->v.name().equals(e.getKey())).count()!=e.getValue())throw new Error("Stock "+e);
 if(!b.get(Kurogane.CONTROL).name().equals("repair")||!b.get(Kurogane.SOS).name().equals("override")
    ||!b.get(Kurogane.REPAIR).name().equals("override"))throw new Error("Missing console");
 
 for(int y=-7;y<=-5;y++)if(!b.get(new BlockPos(0,y,-12)).name().equals("pipe"))throw new Error();
 for(int x=-2;x<=2;x++)for(int y=-2;y<=2;y++)for(int z=-2;z<=2;z++){
 if(Math.max(Math.abs(x),Math.max(Math.abs(y),Math.abs(z)))!=2||x==0&&(y==0&&z==2||y==-2&&z==0))continue;
 if(!b.get(Kurogane.CORE.offset(x,y,z)).name().equals("shield"))throw new Error("shield");
 }
 for(int z=-37;z<=-8;z++)if(b.containsKey(new BlockPos(-14,-3,z)))throw new Error("duct");
 for(int i=0;i<4;i++){
    if(OutpostRules.escalate(i,true,false)!=Math.min(i+1,3)||OutpostRules.escalate(i,false,true)!=Math.min(i+1,3)
       ||OutpostRules.escalate(i,false,false)!=i)throw new Error("Alarm");
 }
 for(int mask=0;mask<16;mask++)
    if(OutpostRules.capturable((mask&1)!=0,(mask&2)!=0,(mask&4)!=0,(mask&8)!=0)!=(mask==14))throw new Error("Capture");
 if(!OutpostRules.protectedPart(true,true,false)||OutpostRules.protectedPart(false,true,false)
    ||OutpostRules.protectedPart(true,true,true)||OutpostRules.protectedPart(true,false,false))throw new Error("Hull");
 if(b.values().stream().filter(v->v.name().equals("shutter")).count()!=6)throw new Error("Gate");
 for(boolean closed:new boolean[]{true,false}){
 if(!closed)b.entrySet().removeIf(e->e.getValue().name().equals("shutter"));
 HashSet<BlockPos> walk=new HashSet<>(); var todo=new ArrayDeque<BlockPos>();todo.add(new BlockPos(0,1,0));
 while(!todo.isEmpty()){
 var u=todo.remove();if(!b.containsKey(u.offset(0,-1,0))||b.containsKey(u)||b.containsKey(u.offset(0,1,0))||!walk.add(u))continue;
 for(var d:List.of(Direction.WEST,Direction.EAST,Direction.NORTH,Direction.SOUTH))for(int h=-1;h<=1;h++)todo.add(u.relative(d,1).offset(0,h,0));}
 for(var v:List.of(Kurogane.CONTROL,Kurogane.HELM,Kurogane.ENGINEERING,Kurogane.PUMP,Kurogane.SERVER,Kurogane.REPAIR,Kurogane.BREAKER,new BlockPos(-11,-4,-8),new BlockPos(-9,-5,0)))
 if((!v.equals(Kurogane.REPAIR))!=walk.stream().anyMatch(w->Math.abs(v.getX()-w.getX())+Math.abs(v.getZ()-w.getZ())<=1&&Math.abs(v.getY()-w.getY())<=1))throw new Error("walk "+v);
 if(!walk.contains(new BlockPos(14,-5,20))||closed==walk.contains(new BlockPos(4,-5,21)))throw new Error("Detour");
 System.out.println("Capture route OK, shutter closed="+closed);
 if(closed)continue;
 int beds=0,steps=0;
 for(var e:b.entrySet()){
    var pos=e.getKey();var state=e.getValue();var n=state.name();
    if(n.equals("lift"))for(var d:Direction.values())
        if(!b.containsKey(pos.relative(d,1)))throw new Error("Uncovered lift "+pos);
    if(n.equals("steps")){
        steps++;
        for(int i=1;i<=2;i++)if(b.containsKey(pos.offset(0,i,0)))throw new Error("Stair clearance "+pos);
    }
    if(n.equals("bed")||n.equals("berth")){
        if(n.equals("bed"))beds++;
        if(b.containsKey(pos.offset(0,0,1)))throw new Error("Bed collision "+pos);
    }
    if(List.of("rack","locker","seat","tank","map","hoist","cross","screen","sofa","cooler","greens","aerial","gunwall","prosthesis","emergency","target").contains(n)&&b.containsKey(pos.offset(0,1,0)))throw new Error("Tall object collision "+pos);
    if(List.of("issue","link","grow","service","console","engineering","pump","server","helm","repair").contains(n)){
        var front=pos.relative(state.facing(),1);
        var at=b.get(front);
        if(at!=null&&!at.name().equals("seat"))throw new Error("Obstructed console "+pos+" "+at);
        if(at==null&&!walk.contains(front))throw new Error("Unreachable screen "+pos);
    }
 }
 if(steps!=23 || beds!=4)throw new Error("Count "+steps+" steps "+beds+" beds");
 System.out.println("Stairs, furniture, screens and lift OK");
 for(int z=-40;z<=-7;z+=11){
    var stand=new BlockPos(-8,1,z);
    if(!b.get(stand).name().equals("interceptor"))throw new Error("Missing jet "+stand);
    for(int x=-12;x<=-8;x++){
        if(!b.get(new BlockPos(x,0,z)).name().equals("rail"))throw new Error("Track");
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)for(int h=1;h<=(x==-12?13:2);h++){
            var volume=new BlockPos(x+dx,h,z+dz);
            if(!volume.equals(stand)&&b.containsKey(volume))throw new Error("Taxi "+volume);
        }
    }
 }
 int containers=0;
 for(var e:b.entrySet()){
    var v=e.getKey();
    String n=e.getValue().name();
    if(List.of("gunwall","prosthesis","cooler","emergency","toolbox","cross","stove","stores","ammo_workbench","weapon_workbench","autodoc_station","link","grow","issue","service","bed","berth","locker").contains(n)){
        if(n.equals("stores"))containers++;
        if(!walk.contains(v)&&List.of(Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST)
           .stream().noneMatch(d->walk.contains(v.relative(d,1))))throw new Error("Inaccessible "+n+" at "+v);
    }
    if(v.getX()==-14 && v.getZ()>=-42 && v.getZ()<=-7 && v.getY()>=-4 && v.getY()<=-2
       && !List.of("lamp","vent").contains(n))throw new Error("Duct "+v);
 }
 for(int side:new int[]{-1,1})for(int z:new int[]{-51,-39,-26,1,12,21}){
    if(side<0&&z==-39)continue;
    for(int door=0;door<2;door++)if(!walk.contains(new BlockPos(side*4,-5,z+door)))throw new Error("Door "+z);
 }
 if(containers!=15)throw new Error("Store count "+containers);
 System.out.println("4 rails, 4 takeoff shafts, 11 double doors and "+containers+" stores OK");
 var seen=new HashSet<BlockPos>();var q=new ArrayDeque<BlockPos>();q.add(Kurogane.CORE.offset(0,-1,0));
 while(!q.isEmpty()){var p=q.remove();if(!b.containsKey(p)||!seen.add(p)||!b.get(p).name().equals("pipe"))continue;
 for(var d:Direction.values())q.add(p.relative(d,1));}
 for(var j:Kurogane.JETS){if(!seen.contains(j.pos())||b.containsKey(j.pos().relative(j.exhaust(),1)))throw new Error(j.toString());}
 System.out.println("Connected jets "+Kurogane.JETS.size()+" blocks "+b.size()+" length "+b.keySet().stream().mapToInt(BlockPos::getZ).summaryStatistics());
 seen.clear();q.add(Kurogane.CORE);
 while(!q.isEmpty()){var p=q.remove();if(!b.containsKey(p)||!seen.add(p))continue;for(var d:Direction.values())q.add(p.relative(d,1));}
 b.keySet().removeAll(seen);
 if(!b.isEmpty())throw new Error("Disconnected hull "+b);
 System.out.println("Detached "+b.size()+" "+b.keySet().stream().limit(5).toList());
 }
}
}
