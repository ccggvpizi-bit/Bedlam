import os, subprocess, tempfile
from pathlib import Path

src=Path(__file__).resolve().parents[1]/'src/main/java/dev/bedlam/raids/FlightControl.java'
jdk=Path(os.environ['JAVA_HOME'])/'bin'
with tempfile.TemporaryDirectory() as tmp:
    test=Path(tmp)/'Check.java'
    test.write_text('''
package dev.bedlam.raids;
import static dev.bedlam.raids.FlightControl.*;
class Check {
 public static void main(String[] args){
    assert settingKey(0)==15 && settingKey(1)==16 && settingKey(3)==17 && settingKey(4)==18;
    assert settingKey(2)<0 && settingKey(8)<0;
    assert limit(-2,false)==0 && limit(0,false)==50 && limit(2,false)==100;
    assert limit(-2,true)==100 && limit(0,true)==100 && limit(2,true)==50;
    assert liftCommand(-2)==100 && liftCommand(0)==100 && liftCommand(2)==70;
    assert canPump(0,0,0) && canPump(2,6,.1);
    assert !canPump(0,2,0) && !canPump(1,0,0) && !canPump(2,0,.4);
    assert vertical(0,1)<0 && vertical(0,-1)>0;
    for(double error:new double[]{-100,0,100}){
        double lift=vertical(error,0);
        assert mixLift(lift,.25)>mixLift(lift,-.25);
        assert Math.abs(mixLift(lift,.25))<=1 && Math.abs(mixLift(lift,-.25))<=1;
    }
    assert yaw(CARRIER,-3.13,3.13,0,1)>0;
    assert yaw(CARRIER,0,0,.2,1)<0;
    assert yaw(PROPELLER,0,0,-.2,135)>0;
    assert stabilize(.1,0,100,10,20,1)<0;
    assert stabilize(0,-.1,100,10,20,1)>0;
    assert stabilize(.1,.2,100,10,20,0)==0;
    assert Math.abs(stabilize(1,1,1e9,0,1,1))<=.78;
    assert guide(CARRIER,false,0,50,0,0,1000,0).forward()==0;
    assert guide(CARRIER,false,0,50,0,0,1000,200).forward()>
           guide(CARRIER,false,0,50,0,0,2000,200).forward();
    assert guide(CARRIER,true,4,0,0,0,1000,200).lateral()>0;
    assert guide(CARRIER,true,0,-4,0,0,1000,200).forward()<0;
    assert !guide(CARRIER,false,0,1,0,5,1000,200).arrived();
    for(double mass:new double[]{10000,50000,150000}){
        double z=0,v=0,main=0,reverse=0;
        boolean hold=false;
        for(int tick=0;tick<6000;tick++){
            var cmd=guide(CARRIER,hold,0,120-z,0,Math.abs(v),mass,9000);
            hold|=cmd.arrived();
            double d=cmd.forward()-v;
            main+=Math.clamp(Math.max(0,throttle(d,mass,36000))-main,-.07,.07);
            reverse+=Math.clamp(Math.max(0,throttle(-d,mass,9000))-reverse,-.07,.07);
            v+=(main*36000-reverse*9000)/mass/20;
            z+=v/20;
        }
        assert hold && Math.abs(120-z)<1 && Math.abs(v)<.5 : mass+" "+z+" "+v;
    }
 }
}
''','utf8')
    subprocess.run([jdk/'javac','-d',tmp,src,test],check=True)
    subprocess.run([jdk/'java','-ea','-cp',tmp,'dev.bedlam.raids.Check'],check=True)
print('Controls, H2 limits, pump, lift, gyro and 3 longitudinal simulations OK')
