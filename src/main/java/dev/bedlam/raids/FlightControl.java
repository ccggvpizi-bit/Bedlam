package dev.bedlam.raids;

/** SI-like units used by Sable. Positive heading turns from +Z towards +X. */
final class FlightControl {
    record Profile(double cruise, double yawGain, double damping, double captureRadius) {}
    static final Profile CARRIER = new Profile(6,1.35,5,4);
    static final Profile PROPELLER = new Profile(8,120,200,3);
    record Order(double course,double forward,double lateral,boolean arrived) {}

    static double yaw(Profile p,double course,double heading,double spin,double limit) {
        double error=Math.atan2(Math.sin(course-heading),Math.cos(course-heading));
        return Math.clamp(error*p.yawGain-spin*p.damping,-limit,limit);
    }

    static Order guide(Profile p,boolean hold,double dx,double dz,double heading,
                       double velocity,double mass,double brakeForce) {
        double distance=Math.hypot(dx,dz);
        boolean arrived=distance<=p.captureRadius && velocity<.65;
        double course=hold||distance<=p.captureRadius?heading:Math.atan2(dx,dz);
        double ahead=dx*Math.sin(heading)+dz*Math.cos(heading);
        double right=dx*Math.cos(heading)-dz*Math.sin(heading);
        double safe=Math.sqrt(1.2*Math.max(0,brakeForce)*distance/Math.max(1,mass));
        double max=Math.min(hold?2:p.cruise,safe);
        double speed=Math.min(max,distance*.32);
        double scale=speed/Math.max(.01,distance);
        if(!hold && distance>p.captureRadius)
            return new Order(course,speed*Math.max(0,ahead/distance),0,false);
        return new Order(course,ahead*scale,right*scale,arrived);
    }

    static int settingKey(int cell){
        return switch(cell){case 0->15;case 1->16;case 3->17;case 4->18;default->-2;};
    }

    static int limit(int bias,boolean lift){
        return lift?100-25*Math.max(0,bias):50+25*bias;
    }
    static int liftCommand(int bias){return 100-15*Math.max(0,bias);}
    static double vertical(double error,double worldRate){
        return Math.clamp(.12*error-.4*worldRate,-1,1);
    }
    static double mixLift(double lift,double correction){
        // Keep differential authority even on large altitude steps.
        double headroom=1-Math.min(.45,Math.abs(correction));
        return Math.clamp(lift,-headroom,headroom)+correction;
    }
    static boolean canPump(int mode,int manual,double velocity){
        return mode!=1 && (mode==2||manual==0) && velocity<.35;
    }

    static double throttle(double error,double mass,double thrust){
        if(thrust<=0)return 0;
        return Math.clamp(error*mass/thrust,-1,1);
    }

    static double stabilize(double tilt,double rate,double inertia,double lever,double force,double gain){
        double torque=(-tilt*.85-rate*1.65)*gain*inertia;
        return Math.clamp(torque/Math.max(1,lever*force),-.78,.78);
    }
}
