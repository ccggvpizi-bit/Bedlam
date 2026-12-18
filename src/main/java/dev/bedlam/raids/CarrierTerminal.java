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
    static final List<String> types=List.of("override","link","grow","issue","service","helm","engineering","pump","server","repair","bed","locker","console","breaker");
    static final Map<ServerPlayer,CarrierTerminal> active=new WeakHashMap<>();
    static boolean accepts(Block b){return types.stream().anyMatch(k->PARTS.get(k)==b);}
    final ServerSubLevel ship;
    final CompoundTag p;
    final BlockPos pos;
    final String type;
    long expires,lastPoll;
    boolean overrideCode, navigation, settings;
    double mapX,mapZ;

    void keepHeading(){
        var nose=ship.logicalPose().orientation().transform(new org.joml.Vector3d(0,0,1));
        p.putDouble("heading",Math.atan2(nose.x,nose.z));
    }

    void instruments(CompoundTag d){
        var pose=ship.logicalPose();
        var nose=pose.orientation().transform(new org.joml.Vector3d(0,0,1));
        var body=dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
        d.putDouble("px",pose.position().x);
        d.putDouble("pz",pose.position().z);
        d.putInt("height",(int)pose.position().y);
        d.putDouble("nose",Math.atan2(nose.x,nose.z));
        d.putDouble("course",p.getInt("flight")==1?Math.atan2(p.getDouble("destX")-pose.position().x,
                p.getDouble("destZ")-pose.position().z):p.getDouble("heading"));
        d.putInt("velocity",body.isValid()?(int)Math.round(body.getLinearVelocity().length()*10):0);
        for(String key:List.of("flight","destX","destZ","gyroMode","gyroOn","warning","altitude"))
            if(p.contains(key))d.put(key,p.get(key).copy());
    }

    boolean helmCommand(ServerPlayer u,int key){
        if(!type.equals("helm")||!captain(u))return false;
        hint="";
        if(key==14&&!navigation){
            settings=!settings;
        }else if(key==10){
            settings=false;
            navigation=!navigation;
            mapX=ship.logicalPose().position().x;
            mapZ=ship.logicalPose().position().z;
        }else if(settings&&key>=15&&key<=18){
            if(key<17){
                double y=Math.clamp(p.getDouble("altitude")+(key==15?-8:8),64,290);
                p.putDouble("altitude",y);
                hint="Целевая высота "+(int)y+" блоков";
            }else if(p.getInt("flight")!=0)hint="Сначала выбери ручной курс";
            else{
                int speed=Math.clamp(p.getInt("speed")+(key==17?-2:2),0,8);
                p.putInt("speed",speed);
                hint="Ручная скорость "+speed+" м/с";
            }
        }else if(!navigation)return false;
        else if(key==11){
            var v=ship.logicalPose().position();
            p.putDouble("destX",v.x);p.putDouble("destZ",v.z);
            p.putDouble("altitude",v.y);
            var nose=ship.logicalPose().orientation().transform(new org.joml.Vector3d(0,0,1));
            p.putDouble("heading",Math.atan2(nose.x,nose.z));
            p.putInt("flight",2);
        }else if(key==12)p.putInt("gyroMode",(p.getInt("gyroMode")+1)%3);
        else if(key==13){
            mapX=ship.logicalPose().position().x;
            mapZ=ship.logicalPose().position().z;
        }else if(key>=1000&&key<1000+121*121){
            double x=mapX+((key-1000)%121-60)*4,z=mapZ+((key-1000)/121-60)*4;
            if(!u.serverLevel().getWorldBorder().isWithinBounds(BlockPos.containing(x,0,z)))hint="За границей мира";
            else{
                p.putDouble("destX",x);p.putDouble("destZ",z);p.putInt("flight",1);
                hint="";
            }
        }else return false;
        render(u);
        return true;
    }
    int target,score;
    long until;
    boolean arcade(){
        return p.getBoolean("outpost") && type.equals("console") &&
                pos.equals(ship.getPlot().getCenterBlock().offset(14,-5,-47));
    }
    boolean desk(){
        var v=pos.subtract(ship.getPlot().getCenterBlock());
        return p.getBoolean("outpost") && type.equals("console") && v.getX()==-9 && v.getY()==-5
                && (v.getZ()==7 || v.getZ()==14);
    }
    int buttons,token,guess,secret,tries;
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
                case "link"->p.getBoolean("outpost")&&rel.equals(CarrierLogistics.RADIO);
                case "grow"->p.getBoolean("outpost")&&rel.equals(CarrierLogistics.FARM);
                case "issue"->p.getBoolean("outpost")&&rel.equals(CarrierLogistics.ISSUE);
                case "service"->p.getBoolean("outpost")&&CarrierLogistics.bay(rel)>=0;
                case "helm"->rel.equals(Kurogane.HELM);
                case "engineering"->rel.equals(Kurogane.ENGINEERING);
                case "pump"->rel.equals(Kurogane.PUMP);
                case "server"->rel.equals(Kurogane.SERVER);
                case "repair"->rel.equals(p.getBoolean("living")?Kurogane.CONTROL:Kurogane.REPAIR);
                case "override"->p.getBoolean("living")&&(rel.equals(Kurogane.REPAIR)||rel.equals(Kurogane.SOS));
                case "breaker"->rel.equals(Kurogane.BREAKER);
                default->true;
            })return;
            var panel=new CarrierTerminal(user,ship,p,pos,t);
            active.put(user,panel);
            panel.render(user);
            return;
        }
    }
    static void attachPlan(ServerPlayer u,BlockPos pos,String type,CompoundTag d){
        var ship=CarrierSecurity.carrier(u.serverLevel(),pos);
        if(!CarrierSecurity.near(u,ship,pos))return;
        var p=ship.getUserDataTag().getCompound("bedlam_raid_ship");
        d.putBoolean("outpost",p.getBoolean("outpost"));
        int y=pos.getY()-ship.getPlot().getCenterBlock().getY();
        d.putString("deck",y>=7?"03 • OPS":y>=0?"02 • AIR":"01 • БАЗА");
        if(!p.getBoolean("living"))return;
        var panel=new CarrierTerminal(u,ship,p,pos,type);
        active.put(u,panel);
        d.putInt("token",panel.token=u.getRandom().nextInt());
        CarrierSecurity.describe(p,u.level().getGameTime(),d);
    }
    boolean valid(ServerPlayer u){
        return u.level().getGameTime()<expires && CarrierSecurity.near(u,ship,pos)
                && CarrierSecurity.carrier(u.serverLevel(),pos)==ship
                && ship.getUserDataTag().getCompound("bedlam_raid_ship")==p
                && u.level().getBlockState(pos).is(PARTS.get(type));
    }
    static void touch(ServerPlayer u,int token,int k){
        var s=active.get(u);
        if(s==null||s.token!=token)return;
        long now=u.level().getGameTime();
        if(k==-1 && now-s.lastPoll<15)return;
        if(!s.valid(u)){s.close(u);return;}
        if(k==-1 && s.p.getBoolean("living")){
            s.lastPoll=now;
            s.expires=now+1200;
            var d=new CompoundTag();
            d.putInt("token",token);d.putBoolean("refresh",true);
            CarrierSecurity.describe(s.p,now,d);
            if(s.navigation&&s.captain(u))s.instruments(d);
            else if(s.type.equals("engineering")||s.type.equals("pump")||s.type.equals("helm")&&s.captain(u))
                s.readings(u,d);
            CarrierLink.send(u,d);
            return;
        }
        if(k>=10&&s.helmCommand(u,k))return;
        if(!OutpostRules.validTouch(s.token,token,k,s.buttons))return;
        s.buttons=0;
        if(s.act(u,k))s.render(u);
    }
    boolean captain(ServerPlayer u){return p.hasUUID("owner")&&p.getUUID("owner").equals(u.getUUID());}
    boolean crew(ServerPlayer u){return captain(u)||p.hasUUID("owner") && u.getUUID().toString().equals(p.getString("mate"));}
    boolean hasCard(ServerPlayer u){
        var stack=u.getMainHandItem();
        var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        return stack.is(CarrierParts.card)&&tag.hasUUID("serial")&&p.hasUUID("serial")
                &&tag.getUUID("serial").equals(p.getUUID("serial"));
    }
    boolean locked(ServerPlayer u){
        return !crew(u) && switch(type){
            case "server"->!p.getBoolean("hacked");
            case "helm"->p.getBoolean("living") && CarrierSecurity.stage(p)==3 && !overrideCode && !hasCard(u);
            case "bed","locker","issue"->!p.getBoolean("access"+u.getUUID());
            default->false;
        };
    }
    void readings(ServerPlayer u,CompoundTag d){
        int bias=p.hasUUID("owner")?p.getInt("bias"):2;
        String state=switch(type){
            case "engineering" -> "H₂ подъём "+FlightControl.limit(bias,true)+"% • ход "+FlightControl.limit(bias,false)
                    +"% • VT60 ≤"+FlightControl.liftCommand(bias)+"%";
            case "helm" -> {
                instruments(d);
                String mode=switch(p.getInt("flight")){case 1->"Маршрут";case 2->"Удержание";default->"Ход "+p.getInt("speed");};
                yield mode+" • Y "+d.getInt("height")+" → "+(int)p.getDouble("altitude")+" • "+d.getInt("velocity")/10.0+" м/с";
            }
            case "pump" -> u.level().getBlockEntity(ship.getPlot().getCenterBlock().offset(Kurogane.CORE)) instanceof CarrierMachine c
                    ?"Вода "+c.water.getFluidAmount()/1000+" / 512 • "+p.getString("pumpStatus"):"Нет реактора";
            case "breaker" -> p.contains("deadline")?"Авария • требуется остановка":p.getBoolean("scram")?"Реактор заглушён":"Нет аварии";
            case "server" -> p.getBoolean("hacked")?"Защита DATA снята":"Защита DATA включена";
            case "bed" -> "Лечение +10 • ожидание "+Math.max(0,(p.getLong("heal")-u.level().getGameTime()+19)/20)+" с";
            case "locker" -> "Личный шкаф • 27 ячеек";
            default -> "Инженер "+(p.contains("mate")?"назначен":"не назначен")+" • ремонт "+(p.getBoolean("offline")?"выкл":"вкл");
        };
        d.putString("state",state);
    }

    String purpose(ServerPlayer u){
        if(arcade())return "Тренировка реакции • выбери ромб";
        if(desk())return "Личные вещи и схема палубы";
        if(locked(u))return "Введи три цифры для доступа";
        if(!crew(u)&&List.of("engineering","pump","grow","service").contains(type))return "Управление доступно капитану и инженеру";
        return switch(type){
            case "helm" -> captain(u)?settings?"Высота и скорость ручного хода":"Выбор курса отменяет автопилот":"Захват после отключения ремонта и DATA";
            case "engineering" -> "Лимиты подачи на сопло • VT60 — предел тяги";
            case "pump" -> "Остановись над океаном • шланг до 96 м";
            case "repair" -> p.hasUUID("owner")?"Только капитан • расходуется железо":"Отключи ремонт для взлома DATA";
            case "server" -> "Доступ к захвату мостика";
            case "override" -> "Подавление тревоги или открытие BAY 01";
            case "breaker" -> "Остановка R-9 только при аварии";
            case "link" -> "Связь с подкреплением • включение экипажем";
            case "grow" -> "Полив из запаса воды R-9";
            case "service" -> "Управление перехватчиком этого бокса";
            case "issue" -> "Один резервный G19 на корабль";
            case "bed" -> "Общий интервал лечения 30 секунд";
            case "locker" -> "Вещи доступны только владельцу";
            default -> "Капитан назначает инженера в радиусе 4 м";
        };
    }

    void render(ServerPlayer u){
        CompoundTag d=new CompoundTag();
        d.putInt("token",token=u.getRandom().nextInt());
        d.putString("title",switch(type){
            case "engineering"->"H₂ • питание двигателей";
            case "helm"->navigation?"Навигация":"Капитанский мостик";
            case "console"->"Допуск инженера";
            default->PARTS.get(type).getName().getString().replace("Арасака • ","");
        });
        readings(u,d);
        d.putString("purpose",purpose(u));
        CarrierSecurity.describe(p,u.level().getGameTime(),d);
        if(type.equals("helm")&&captain(u)){
            d.putBoolean("pilot",true);
            if(settings){
                d.putBoolean("settings",true);
                d.putString("title","Параметры полёта");
                d.putString("k0","Снизить на 8|блоков");
                d.putString("k1","Подняться на|8 блоков");
                if(p.getInt("flight")==0){
                    d.putString("k3","Скорость|−2 м/с");
                    d.putString("k4","Скорость|+2 м/с");
                }
                d.putString("hint",hint.isEmpty()?"Высота 64–290 • ручной ход 0–8 м/с":hint);
                buttons=0;
                CarrierLink.send(u,d);
                return;
            }
            if(navigation){
                d.putBoolean("nav",true);
                d.putDouble("mapX",mapX);d.putDouble("mapZ",mapZ);
                d.putString("hint",hint);
                instruments(d);
                buttons=0;
                CarrierLink.send(u,d);
                return;
            }
        }
        String keys;
        if(arcade()){
            d.putString("title","REST • Реакция");
            d.putString("state","Серия "+score+"   /   Рекорд борта "+p.getInt("best"));
            if(until==0)keys="Начать";
            else {
                String[] grid=new String[9];
                Arrays.fill(grid,"·");grid[target]="◆";
                keys=String.join("|",grid);
            }
            if(hint.isEmpty())hint="Нажимай ромб за 2 секунды";
        }else if(desk()){
            d.putString("title","Каюта • "+u.getGameProfile().getName());
            d.putString("state","Личный терминал");
            keys="Хранилище|План";
        }else if(type.equals("server")&&!p.getBoolean("offline")&&!p.hasUUID("owner")){
            d.putString("state","Кинцуги восстанавливает защиту DATA");
            hint=p.getBoolean("living")?"Отключи REPAIR CONTROL в BAY 04":"Отключи ремонт через вентиляцию";
            keys="Проверить";
        }else if(locked(u)){
            d.putString("state","Код • "+(guess==0?"_":guess)+"    Попытка "+(tries+1)+"/10");
            keys="1|2|3|4|5|6|7|8|9";
            if(hint.isEmpty())hint=type.equals("helm")?"Нет карты • резервный код OPS, цифры 1–9":"Три цифры 1–9. Сравни с подсказкой.";
        } else keys=switch(type){
            case "link"->{
                boolean on=CarrierLogistics.linked(u.serverLevel(),ship.getPlot().getCenterBlock(),p);
                d.putString("state",(on?"В эфире":"Нет связи")+"  /  "+(p.getBoolean("called")?"Резерв исчерпан":p.contains("dispatch")?"Запрос отправляется":"Ожидание рейда"));
                yield "Глушить связь|Вернуть связь|Обновить";
            }
            case "grow"->{
                d.putString("state",(p.getBoolean("irrigate")?p.getString("cropStatus"):"Остановлено")+"   "+p.getInt("growth")+" / 180 с");
                if(hint.isEmpty())hint="Семя + 1 ведро из R-9 → 1 пшеница";
                yield "Начать полив|Пауза полива|Обновить";
            }
            case "issue"->{
                d.putString("state",p.contains("sidearm")?"BAY 01 • G19 в наличии":"BAY 01 • резерв исчерпан");
                yield "Получить G19";
            }
            case "service"->{
                int i=CarrierLogistics.bay(pos.subtract(ship.getPlot().getCenterBlock()));
                boolean parked=u.level().getBlockState(pos.offset(0,0,-4)).is(PARTS.get("interceptor"));
                String hp=(p.contains("hp"+i)?(int)p.getFloat("hp"+i):32)+"/32";
                d.putString("state","AIR 0"+(i+1)+"  •  "+(parked?hp:"Вне бокса")+"  /  "+(p.getBoolean("ground"+i)?"Стоп":p.getBoolean("roll"+i)?"Палуба":"Авто"));
                if(hint.isEmpty())hint="Ремонт +8 • слиток железа в ящике";
                yield "Вернуть~в ангар|Ремонт +8|Автовылет|На палубу|Обновить";
            }
            case "helm"->captain(u)?"Северо-запад|Север|Северо-восток|Запад|Стоп|Восток|Юго-запад|Юг|Юго-восток":
                    p.hasUUID("owner")?"Только капитан":"Захват";
            case "engineering"->{
                if(hint.isEmpty())hint="Подача H₂ на подъём по режимам • 100 / 100 / 50 %";
                yield "Только подъём~Ход 0%|Смешанный~Ход 50%|Приоритет~хода 100%";
            }
            case "pump"->"Опустить~шланг|Поднять~шланг|Обновить";
            case "bed"->"Лечение";
            case "locker"->"Открыть";
            case "override"->{
                d.putString("state","Аварийный пульт • SOS / TECH");
                if(hint.isEmpty())hint="Носовые башни и вход 01 • откат 180 с";
                yield "Подавить~тревогу 60 с|Открыть 01~на 90 с|Обновить";
            }
            case "repair"->{
                d.putString("state",p.getBoolean("offline")?"Ремонт остановлен":p.getBoolean("hacked")?"Ремонт включён • DATA открыта":"Ремонт корпуса и защита DATA активны");
                if(hint.isEmpty()&&!p.hasUUID("owner"))hint=p.getBoolean("offline")?"Теперь доступен сервер DATA":"Отключение откроет взлом DATA";
                yield p.getBoolean("offline")?(p.getBoolean("living")&&!captain(u)?"Проверить":"Включить"):"Отключить";
            }
            case "server"->"Диагностика";
            case "breaker"->"Заглушить~реактор";
            default->"Назначить~инженера|Отозвать~допуск|Проверить~системы";
        };
        int i=0;
        for(String key:keys.split("[|]"))d.putString("k"+i++,key.replace('~','|'));
        d.putString("hint",hint);
        buttons=i;
        CarrierLink.send(u,d);
    }
    boolean act(ServerPlayer u,int k){
        long now=u.level().getGameTime();
        if(arcade()){
            hint="";
            if(until!=0){
                if(now>until||k!=target){hint="Серия прервана";score=0;until=0;return true;}
                score++;
                p.putInt("best",Math.max(score,p.getInt("best")));
            }
            until=now+40;
            target=u.getRandom().nextInt(9);
            return true;
        }
        if(desk()){
            close(u);
            if(k==0)storage(u);
            else {
                var d=new CompoundTag();
                attachPlan(u,pos,type,d);d.putString("plan","bunk");d.putString("title","Схема базы");
                CarrierLink.send(u,d);
            }
            return false;
        }
        if(type.equals("server")&&!p.getBoolean("offline")&&!crew(u)){hint="Сначала отключи ремонтный узел";return true;}
        if(locked(u)){
            guess=guess*10+k+1;
            if(guess<100)return true;
            if(guess!=secret){
                hint=guess+(guess<secret?"  •  код больше":"  •  код меньше");
                guess=0;
                if(type.equals("server")||type.equals("helm"))CarrierSecurity.escalate(p,now,true);
                if(++tries==10){
                    tries=0;
                    secret=111+100*u.getRandom().nextInt(9)+10*u.getRandom().nextInt(9)+u.getRandom().nextInt(9);
                    hint="Код сменился • попробуй снова";
                }
                return true;
            }
            if(type.equals("helm"))overrideCode=true;
            else p.putBoolean(type.equals("server")?"hacked":"access"+u.getUUID(),true);
            hint="Доступ открыт";
            return true;
        }
        hint="";
        switch(type){
            case "link"->{
                if(k==0&&(!p.hasUUID("owner")||crew(u))){p.putBoolean("silent",true);p.remove("dispatch");}
                else if(k==1&&crew(u))p.putBoolean("silent",false);
                else if(k!=2)hint="Требуется допуск";
            }
            case "issue"->{
                var stack=net.minecraft.world.item.ItemStack.parseOptional(u.registryAccess(),p.getCompound("sidearm"));
                if(stack.isEmpty())hint="Резерв исчерпан";
                else if(u.getInventory().getFreeSlot()<0)hint="Нет свободной ячейки";
                else {
                    p.remove("sidearm");
                    if(!u.getInventory().add(stack)){
                        p.put("sidearm",stack.save(u.registryAccess()));
                        hint="Выдача отменена";
                    }else hint="Выдано • G19";
                }
            }
            case "grow","service"->{
                if(!crew(u)){hint="Нужен допуск капитана";break;}
                if(type.equals("grow")){
                    if(k<2)p.putBoolean("irrigate",k==0);
                    break;
                }
                int i=CarrierLogistics.bay(pos.subtract(ship.getPlot().getCenterBlock()));
                if(k==4)break;
                if(k!=1){
                    p.putBoolean("ground"+i,k==0);
                    p.putBoolean("roll"+i,k==3);
                    break;
                }
                var box=CarrierLogistics.bin(u.serverLevel(),pos.offset(1,0,0));
                int slot=CarrierLogistics.slot(box,net.minecraft.world.item.Items.IRON_INGOT);
                if(!u.level().getBlockState(pos.offset(0,0,-4)).is(PARTS.get("interceptor"))||p.hasUUID("wing"+i))hint="Бокс пуст";
                else if(!p.contains("hp"+i)||p.getFloat("hp"+i)>=32)hint="Исправен";
                else if(slot<0)hint="Нет железа";
                else {
                    box.removeItem(slot,1);
                    p.putFloat("hp"+i,OutpostRules.repaired(p.getFloat("hp"+i),true,true));
                    hint="Ремонт выполнен";
                }
            }
            case "override"->{
                if(p.hasUUID("owner")&&!crew(u)){hint="Нет допуска";break;}
                if(k==2)break;
                String cooldown=k==0?"quietReady":"sectorReady";
                if(p.getLong(cooldown)>now){hint="Перезарядка "+((p.getLong(cooldown)-now+19)/20)+" с";break;}
                p.putLong(cooldown,now+3600);
                if(k==0){
                    p.putLong("quietUntil",now+1200);
                    p.putLong("nextAlarm",now+2400);
                    p.remove("dispatch");
                    hint="Тревога подавлена на 60 с";
                }else {
                    p.putLong("sectorUntil",now+1800);
                    hint="BAY 01 и носовые башни • 90 с";
                }
            }
            case "repair"->{
                if(!p.hasUUID("owner")){
                    if(p.getBoolean("living")){
                        if(!p.getBoolean("offline"))CarrierSecurity.escalate(p,now,true);
                        p.putBoolean("offline",true);
                    }else p.putBoolean("offline",!p.getBoolean("offline"));
                }else if(captain(u))p.putBoolean("offline",!p.getBoolean("offline"));
                hint=p.getBoolean("offline")?"Ремонт отключён":"Ремонт активен";
            }
            case "helm"->{
                if(!p.hasUUID("owner")){
                    if(!p.getBoolean("offline")||!p.getBoolean("hacked"))hint="Отключи ремонт и взломай сервер";
                    else if(!OutpostRules.capturable(p.hasUUID("owner"),p.getBoolean("offline"),p.getBoolean("hacked"),
                            hasCard(u)||overrideCode&&p.getBoolean("living")))hint="Нужна карта капитана этого борта";
                    else {
                        p.putUUID("owner",u.getUUID());p.putString("captain",u.getGameProfile().getName());
                        keepHeading();p.putInt("speed",0);p.putInt("bias",-2);p.putBoolean("offline",false);
                        p.putDouble("altitude",ship.logicalPose().position().y());
                        p.remove("alarm");p.remove("alert");p.remove("nextAlarm");p.remove("dispatch");
                        ship.setName("Куроганэ • "+p.getString("captain"));
                        hint="Захвачено. Распредели H₂ на пульте.";
                    }
                } else if(captain(u)){
                    p.putInt("flight",0);
                    if(k==4){keepHeading();p.putInt("speed",0);}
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
                }else if(k<3){
                    p.putInt("bias",2*k-2);
                    hint="Подача обновится в течение секунды";
                }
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

