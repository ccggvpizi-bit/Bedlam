package dev.bedlam.raids;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import static dev.bedlam.raids.CarrierParts.PARTS;

final class CarrierTerminal {
    static final List<String> types=List.of("helm","engineering","pump","server","repair","bed","locker","console","breaker");
    static final Map<ServerPlayer,CarrierTerminal> active=new WeakHashMap<>();
    static boolean accepts(Block b){return types.stream().anyMatch(k->PARTS.get(k)==b);}
    final ServerSubLevel ship;
    final CompoundTag p;
    final BlockPos pos;
    final String type;
    final long expires;
    int token,guess,secret,tries;
    String hint="";
    CarrierTerminal(ServerPlayer user,ServerSubLevel ship,CompoundTag p,BlockPos pos,String type){
        this.ship=ship;this.p=p;this.pos=pos.immutable();this.type=type;
        expires=user.level().getGameTime()+1200;
        secret=111+100*user.getRandom().nextInt(9)+10*user.getRandom().nextInt(9)+user.getRandom().nextInt(9);
    }
    static void open(ServerPlayer user,ServerSubLevel ship,CompoundTag p,BlockPos pos){
        var b=user.level().getBlockState(pos).getBlock();
        for(String t:types)if(b==PARTS.get(t)){
            var rel=pos.subtract(ship.getPlot().getCenterBlock());
            if(!switch(t){
                case "helm"->rel.equals(Kurogane.HELM);
                case "engineering"->rel.equals(Kurogane.ENGINEERING);
                case "pump"->rel.equals(Kurogane.PUMP);
                case "server"->rel.equals(Kurogane.SERVER);
                case "repair"->rel.equals(Kurogane.REPAIR);
                case "breaker"->rel.equals(Kurogane.BREAKER);
                default->true;
            })return;
            var panel=new CarrierTerminal(user,ship,p,pos,t);
            active.put(user,panel);
            panel.render(user);
            return;
        }
    }
    boolean valid(ServerPlayer u){
        return u.isAlive() && !u.isSpectator() && !ship.isRemoved() && u.level()==ship.getLevel()
            && u.level().getGameTime()<expires && u.level().getBlockState(pos).is(PARTS.get(type))
            && Math.min(u.distanceToSqr(ship.logicalPose().transformPosition(Vec3.atCenterOf(pos))),
                    u.distanceToSqr(Vec3.atCenterOf(pos)))<49;
    }
    static void touch(ServerPlayer u,int token,int k){
        var s=active.get(u);
        if(s==null||s.token!=token||k<0||k>8||!s.valid(u))return;
        if(s.act(u,k))s.render(u);
    }
    boolean captain(ServerPlayer u){return p.hasUUID("owner")&&p.getUUID("owner").equals(u.getUUID());}
    boolean crew(ServerPlayer u){return captain(u)||p.hasUUID("owner") && u.getUUID().toString().equals(p.getString("mate"));}
    boolean locked(ServerPlayer u){
        return !crew(u) && switch(type){
            case "server"->!p.getBoolean("hacked");
            case "bed","locker"->!p.getBoolean("access"+u.getUUID());
            default->false;
        };
    }
    void render(ServerPlayer u){
        CompoundTag d=new CompoundTag();
        d.putInt("token",token=u.getRandom().nextInt());
        d.putString("title",PARTS.get(type).getName().getString().replace("Арасака • ",""));
        d.putString("state","Ход "+p.getInt("speed")+"   Высота "+(int)p.getDouble("altitude")+"   H₂ → тяга "+(50+p.getInt("bias")*25)+"%");
        String keys;
        if(locked(u)){
            d.putString("state","Код • "+(guess==0?"_":guess)+"    Попытка "+(tries+1)+"/10");
            keys="1|2|3|4|5|6|7|8|9";
            if(hint.isEmpty())hint="Три цифры. Сравни код с подсказкой.";
        } else keys=switch(type){
            case "helm"->captain(u)?"СЗ|Север|СВ|Запад|Стоп|Восток|ЮЗ|Юг|ЮВ":"Захват";
            case "engineering"->"Подъём|Баланс|Тяга|Высота −8|Ход −2|Высота +8|Ход +2";
            case "pump"->{
                if(u.level().getBlockEntity(ship.getPlot().getCenterBlock().offset(Kurogane.CORE)) instanceof CarrierMachine c)
                    d.putString("state","Вода "+c.water.getFluidAmount()/1000+" / 512   •   "+p.getString("pumpStatus"));
                yield "Шланг ↓|Шланг ↑|Обновить";
            }
            case "bed"->"Лечение";
            case "locker"->"Открыть";
            case "repair"->p.getBoolean("offline")?"Включить":"Отключить";
            case "server"->"Диагностика";
            case "breaker"->"Авар. стоп";
            default->"Ближний → H₂|Снять допуск|Состояние";
        };
        int i=0;
        for(String key:keys.split("[|]"))d.putString("k"+i++,key);
        d.putString("hint",hint);
        CarrierLink.send(u,d);
    }
    boolean act(ServerPlayer u,int k){
        long now=u.level().getGameTime();
        if(type.equals("server")&&!p.getBoolean("offline")&&!crew(u)){hint="Сначала отключи ремонтный узел";return true;}
        if(locked(u)){
            guess=guess*10+k+1;
            if(guess<100)return true;
            if(guess!=secret){
                hint=guess+(guess<secret?"  •  код больше":"  •  код меньше");
                guess=0;
                if(++tries==10){close(u);return false;}
                return true;
            }
            p.putBoolean(type.equals("server")?"hacked":"access"+u.getUUID(),true);
            hint="Доступ открыт";
            return true;
        }
        hint="";
        switch(type){
            case "repair"->{
                if(!p.hasUUID("owner")||captain(u))p.putBoolean("offline",!p.getBoolean("offline"));
                hint=p.getBoolean("offline")?"Ремонт отключён":"Ремонт активен";
            }
            case "helm"->{
                if(!p.hasUUID("owner")){
                    var stack=u.getMainHandItem();
                    var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
                    if(!p.getBoolean("offline")||!p.getBoolean("hacked"))hint="Отключи ремонт и взломай сервер";
                    else if(!stack.is(CarrierParts.card)||!tag.hasUUID("serial")||!tag.getUUID("serial").equals(p.getUUID("serial")))hint="Нужна карта капитана этого борта";
                    else {
                        p.putUUID("owner",u.getUUID());p.putString("captain",u.getGameProfile().getName());
                        p.putInt("speed",0);p.putInt("bias",-2);p.putBoolean("offline",false);
                        p.putDouble("altitude",ship.logicalPose().position().y());
                        ship.setName("Куроганэ • "+p.getString("captain"));
                        hint="Захвачено. Распредели H₂ на пульте.";
                    }
                } else if(captain(u)){
                    if(k==4)p.putInt("speed",0);
                    else {
                        p.putDouble("heading",Math.atan2(k%3-1,k/3-1));
                        if(p.getInt("speed")==0)p.putInt("speed",2);
                    }
                } else hint="Только капитан";
            }
            case "engineering","pump"->{
                if(!crew(u)){hint="Нужен допуск капитана";break;}
                if(type.equals("pump")){
                    if(k<2)p.putBoolean("hose",k==0);
                    hint="Остановись над океаном. Шланг 96 м.";
                } else if(k<3)p.putInt("bias",2*k-2);
                else if(k==3||k==5)p.putDouble("altitude",Math.clamp(p.getDouble("altitude")+(k-4)*8,64,290));
                else if(k==4||k==6)p.putInt("speed",Math.clamp(p.getInt("speed")+(k-5)*2,0,8));
            }
            case "bed"->{
                if(now>=p.getLong("heal")){u.heal(10);p.putLong("heal",now+600);hint="Лечение завершено";}
                else hint="Зарядка капсулы";
            }
            case "locker"->{close(u);storage(u);return false;}
            case "breaker"->{if(p.contains("deadline")){p.remove("deadline");p.putBoolean("scram",true);hint="Реактор заглушён";}}
            default->{
                if(type.equals("console")&&captain(u)&&k<2){
                    if(k==1){p.remove("mate");hint="Допуск снят";}
                    else {
                        var other=u.serverLevel().players().stream().filter(v->v!=u&&!v.isSpectator()&&u.distanceToSqr(v)<16)
                                .min(Comparator.comparingDouble(v->u.distanceToSqr(v))).orElse(null);
                        if(other!=null){p.putString("mate",other.getUUID().toString());hint="Инженер • "+other.getGameProfile().getName();}
                        else hint="Инженер должен быть рядом";
                    }
                } else hint="Ремонт "+(p.getBoolean("offline")?"ВЫКЛ":"ВКЛ")+" / Сервер "+(p.getBoolean("hacked")?"открыт":"закрыт");
            }
        }
        return true;
    }
    void close(ServerPlayer u){
        active.remove(u);var d=new CompoundTag();d.putBoolean("close",true);CarrierLink.send(u,d);
    }
    void storage(ServerPlayer u){
        String key="locker"+pos.subtract(ship.getPlot().getCenterBlock()).asLong()+u.getUUID();
        var box=new SimpleContainer(27){
            public boolean stillValid(net.minecraft.world.entity.player.Player player){return player==u&&valid(u);}
        };
        box.fromTag(p.getList(key,10),u.registryAccess());
        box.addListener(c->p.put(key,box.createTag(u.registryAccess())));
        u.openMenu(new SimpleMenuProvider((id,inv,user)->ChestMenu.threeRows(id,inv,box),Component.literal("Личный шкафчик")));
    }
}

