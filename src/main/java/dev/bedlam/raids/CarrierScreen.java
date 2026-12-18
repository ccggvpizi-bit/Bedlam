package dev.bedlam.raids;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

final class CarrierScreen extends Screen {
    private final CompoundTag data;
    private CarrierScreen(CompoundTag data){super(Component.literal(data.getString("title")));this.data=data;}
    static void show(CompoundTag data){
        Minecraft mc=Minecraft.getInstance();
        if(data.getBoolean("refresh")){
            if(mc.screen instanceof CarrierScreen s && s.data.getInt("token")==data.getInt("token"))
                s.data.merge(data);
            return;
        }
        if(data.getBoolean("close")){
            if(mc.screen instanceof CarrierScreen) mc.setScreen(null);
        } else mc.setScreen(new CarrierScreen(data));
    }
    private int ticks;
    @Override public void tick(){
        if(data.contains("stage")&&++ticks%20==0)
            PacketDistributor.sendToServer(new CarrierLink.Touch(data.getInt("token"),-1));
    }
    public boolean isPauseScreen(){return false;}
    private int hit(double mx,double my){
        int x=(int)mx-width/2+131,y=(int)my-height/2+40;
        if(x<0||y<0||x>=264||y>=99||x%88>=85||y%33>=30)return -1;
        return x/88+3*(y/33);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        int key=hit(x,y);
        if(button==0 && key>=0 && data.contains("k"+key)){
            PacketDistributor.sendToServer(new CarrierLink.Touch(data.getInt("token"),key));
            return true;
        }
        return super.mouseClicked(x,y,button);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        int x=width/2-144,y=height/2-90;
        g.fill(x,y,x+288,y+180,0xfa081521);
        g.fill(x,y,x+288,y+3,0xfffd3147);
        g.drawString(font,"▲ ARASAKA   /   "+title.getString(),x+12,y+11,0xffff5265,false);
        if(data.contains("stage")){
            int seconds=data.getInt("seconds");
            String status=data.getString("security")+(seconds>0?" "+seconds+"с":"")
                    +" | Ремонт "+(data.getBoolean("offline")?"−":"+")+" | DATA "+(data.getBoolean("hacked")?"+":"−");
            g.fill(x,y-18,x+288,y,0xff142330);
            g.fill(x,y+180,x+288,y+198,0xff142330);
            g.drawCenteredString(font,font.plainSubstrByWidth(status,282),x+144,y-13,0xffffac65);
            g.drawCenteredString(font,font.plainSubstrByWidth(data.getString("goal"),282),x+144,y+185,0xff54ffe0);
        }
        if(data.contains("plan")){
            plan(g,x,y,mx,my);
            return;
        }
        g.drawString(font,data.getString("state"),x+12,y+29,0xffaffaff,false);
        for(int i=0;i<9;i++){
            int u=x+13+i%3*88,v=y+50+i/3*33;
            if(!data.contains("k"+i))continue;
            boolean hot=hit(mx,my)==i;
            g.fill(u,v,u+85,v+30,hot?0xff167885:0xff143344);
            g.fill(u,v+28,u+85,v+30,hot?0xfffc4655:0xff48cbd1);
            g.drawCenteredString(font,data.getString("k"+i),u+42,v+10,0xffe6fcff);
        }
        g.drawString(font,data.getString("hint"),x+12,y+158,0xffe2b567,false);
    }

    private void plan(GuiGraphics g,int x,int y,int mx,int my){
        String selected=switch(data.getString("plan")){
            case "repair_sign"->"shop";case "security_sign"->"data";case "bridge_sign"->"ops";
            default->data.getString("plan");
        };
        if(data.contains("deck"))g.drawCenteredString(font,"ПАЛУБА "+data.getString("deck"),x+144,y+30,0xff8adfe6);
        g.drawString(font,"◀ КОРМА",x+12,y+30,0xffbecad5,false);
        g.drawString(font,"НОС ▶",x+237,y+30,0xffbecad5,false);
        // Longitudinal stations correspond to the bulkheads in Kurogane.interior.
        int[] z={-57,-30,-17,-5,5,20,52};
        String[][] rooms={{"BAY","FUEL","CORE","BUNK","DATA","BAY"},
                          {"BAY","FUEL","CORE","MED","BUNK","BAY"}};
        boolean base=data.getBoolean("outpost");
        if(base){
            rooms=new String[][]{{"REST","FARM","FUEL","CORE","COM","DATA","01","04","GYM"},
                    {"MESS","TECH","FUEL","CORE","MED","BUNK","02","03","SOS"}};
        }
        String info="Наведи на сектор • жёлтым отмечен трап";
        g.fill(x+13,y+78,x+199,y+98,0xff183846);
        for(int side=0;side<2;side++)for(int i=0;i<rooms[side].length;i++){
            int u=base?0:x+13+(z[i]+57)*12/5,v=y+46+side*54,end=base?0:x+13+(z[i+1]+57)*12/5;
            if(base){
                u=x+13+29*i;
                end=u+29;
            }
            String name=rooms[side][i];
            int color=switch(name){
                case "MED"->0xff35faba;
                case "FUEL"->0xff55dafa;
                case "CORE"->0xffff4737;
                case "DATA","COM"->0xff62b8ff;
                case "01"->0xffff3c36;
                case "02"->0xffab7fff;
                case "04"->0xffffdb2f;
                case "FARM"->0xff58f581;
                case "BUNK"->0xffca92ff;
                default->0xffffba35;
            };
            boolean over=mx>=u&&mx<end&&my>=v&&my<v+30;
            String key=switch(name){
                case "01"->"arms";case "02"->"bio";case "03"->"food";case "04"->"shop";
                case "COM"->"radio";default->name;
            };
            if(over)info=switch(name){
                case "01"->"BAY 01 • арсенал и верстаки";
                case "02"->"BAY 02 • бионика и автодок";
                case "03"->"BAY 03 • снабжение";
                case "04"->"BAY 04 • управление ремонтом";
                case "COM"->"COMMS • радиоузел";
                case "FARM"->"Гидропоника • полив от R-9";
                case "TECH"->"Кинцуги • доступ через вентиляцию";
                case "GYM"->"Тренировочная зона";
                case "REST"->"Комната отдыха";
                case "MESS"->"Столовая";
                case "SOS"->"Аварийный пост";
                case "MED"->"Медблок • капсулы лечения";
                case "DATA"->"Серверная • пульт безопасности";
                case "BUNK"->"Каюты экипажа";
                case "CORE"->"Реактор R-9 • реле аварийной остановки";
                case "FUEL"->"Цистерны морской воды";
                default->"Грузовые отсеки и технические помещения";
            };
            if(name.equals(switch(data.getInt("stage")){case 1->"04";case 2->"DATA";default->"";}))
                g.fill(u-1,v-2,end,v+32,0xff54ffe0);
            g.fill(u,v,end-1,v+30,over||selected.equalsIgnoreCase(key)?0xff315268:0xff112838);
            g.fill(u,v,end-1,v+2,color);
            g.drawCenteredString(font,name,(u+end)/2,v+11,color);
        }
        g.drawString(font,data.getBoolean("gate")?"01 закрыт • через DATA":data.getBoolean("sector")?"01 открыт • нос выкл":data.contains("stage")?"01 открыт • DATA ↔ 04":"ГЛАВНЫЙ ПРОХОД",x+16,y+84,0xff8adfe6,false);
        g.fill(x+162,y+83,x+175,y+93,0xffffba35);
        g.drawString(font,info,x+12,y+142,0xffeefaff,false);
        if(data.getInt("stage")==3||selected.equals("ops"))g.fill(x+9,y+156,x+97,y+174,0xff225854);
        g.drawString(font,data.contains("stage")?"OPS ↑ трап у BUNK • SOS / TECH ↓ тревога":base?"OPS • мостик    AIR • ангары на палубе":"OPS • мостик над полётной палубой",x+12,y+160,0xffff6877,false);
    }
}
