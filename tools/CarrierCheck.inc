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
 var b=new Kurogane().build();
 
 for(int y=-7;y<=-5;y++)if(!b.get(new BlockPos(0,y,-12)).name().equals("pipe"))throw new Error();
 for(int x=-2;x<=2;x++)for(int y=-2;y<=2;y++)for(int z=-2;z<=2;z++){
 if(Math.max(Math.abs(x),Math.max(Math.abs(y),Math.abs(z)))!=2||x==0&&(y==0&&z==2||y==-2&&z==0))continue;
 if(!b.get(Kurogane.CORE.offset(x,y,z)).name().equals("shield"))throw new Error("shield");
 }
 for(int z=-37;z<=-8;z++)if(b.containsKey(new BlockPos(-14,-3,z)))throw new Error("duct");
 var walk=new HashSet<BlockPos>(); var todo=new ArrayDeque<BlockPos>();todo.add(new BlockPos(0,1,0));
 while(!todo.isEmpty()){
 var u=todo.remove();if(!b.containsKey(u.offset(0,-1,0))||b.containsKey(u)||b.containsKey(u.offset(0,1,0))||!walk.add(u))continue;
 for(var d:List.of(Direction.WEST,Direction.EAST,Direction.NORTH,Direction.SOUTH))for(int h=-1;h<=1;h++)todo.add(u.relative(d,1).offset(0,h,0));}
 for(var v:List.of(Kurogane.HELM,Kurogane.ENGINEERING,Kurogane.PUMP,Kurogane.SERVER,Kurogane.REPAIR,Kurogane.BREAKER,new BlockPos(-11,-4,-8),new BlockPos(-9,-5,0)))
 if((!v.equals(Kurogane.REPAIR))!=walk.stream().anyMatch(w->Math.abs(v.getX()-w.getX())+Math.abs(v.getZ()-w.getZ())<=1&&Math.abs(v.getY()-w.getY())<=1))throw new Error("walk "+v);
 int beds=0,steps=0;
 for(var e:b.entrySet()){
    var pos=e.getKey();var state=e.getValue();var n=state.name();
    if(n.equals("lift"))for(var d:Direction.values())
        if(!b.containsKey(pos.relative(d,1)))throw new Error("Uncovered lift "+pos);
    if(n.equals("steps")){
        steps++;
        for(int i=1;i<=2;i++)if(b.containsKey(pos.offset(0,i,0)))throw new Error("Stair clearance "+pos);
    }
    if(n.equals("bed")){
        beds++;
        if(b.containsKey(pos.offset(0,0,1)))throw new Error("Bed collision "+pos);
    }
    if(List.of("rack","locker","seat","tank","map").contains(n)&&b.containsKey(pos.offset(0,1,0)))throw new Error("Tall object collision "+pos);
    if(List.of("console","engineering","pump","server","helm","repair").contains(n)){
        var front=pos.relative(state.facing(),1);
        var at=b.get(front);
        if(at!=null&&!at.name().equals("seat"))throw new Error("Obstructed console "+pos+" "+at);
        if(at==null&&!n.equals("repair")&&!walk.contains(front))throw new Error("Unreachable screen "+pos);
    }
 }
 if(steps!=23 || beds!=15)throw new Error("Count "+steps+" steps "+beds+" beds");
 System.out.println("Stairs, furniture, screens and lift OK");
 var seen=new HashSet<BlockPos>();var q=new ArrayDeque<BlockPos>();q.add(Kurogane.CORE.offset(0,-1,0));
 while(!q.isEmpty()){var p=q.remove();if(!b.containsKey(p)||!seen.add(p)||!b.get(p).name().equals("pipe"))continue;
 for(var d:Direction.values())q.add(p.relative(d,1));}
 for(var j:Kurogane.JETS){if(!seen.contains(j.pos())||b.containsKey(j.pos().relative(j.exhaust(),1)))throw new Error(j.toString());}
 System.out.println("Connected jets "+Kurogane.JETS.size()+" blocks "+b.size()+" length "+b.keySet().stream().mapToInt(BlockPos::getZ).summaryStatistics());
 seen.clear();q.add(Kurogane.CORE);
 while(!q.isEmpty()){var p=q.remove();if(!b.containsKey(p)||!seen.add(p))continue;for(var d:Direction.values())q.add(p.relative(d,1));}
 b.keySet().removeAll(seen);
 if(!b.isEmpty())throw new Error("Disconnected hull");
 System.out.println("Detached "+b.size()+" "+b.keySet().stream().limit(5).toList());
 }
}
