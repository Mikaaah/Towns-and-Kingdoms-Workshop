import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.FluidStack;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageFluidHandler;
import static net.p3pp3rf1y.sophisticatedcore.init.ModFluids.LEGACY;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.*;
import static nl.townsandkingdoms.core.compat.xp.ExperienceBridge.*;

class Behavior {
    static int checks;
    static final Fluid XP=BuiltInRegistries.CEI;
    static final String key="tnk_xp_bridge_remainder";
    static void expect(boolean b,String m){if(!b)throw new AssertionError(m);checks++;}
    static class Tank implements IStorageFluidHandler {
        int capacity,qty;
        Fluid type;
        boolean bypass;
        Tank(int capacity){this.capacity=capacity;}
        public int fill(FluidStack f,FluidAction action,boolean bypass){
            this.bypass=bypass;
            if(qty>0&&type!=f.getFluid())return 0;
            int k=Math.min(capacity-qty,f.getAmount());
            if(action==EXECUTE){qty+=k;type=f.getFluid();}
            return k;
        }
        public FluidStack drain(FluidStack f,FluidAction action,boolean bypass){
            this.bypass=bypass;
            if(qty==0||type!=f.getFluid())return FluidStack.EMPTY;
            int k=Math.min(qty,f.getAmount());
            if(action==EXECUTE)qty-=k;
            return f.copyWithAmount(k);
        }
    }
    public static void main(String[] args)throws Exception{
        expect(nativeXp()==XP && nativeXp()!=LEGACY,"wrong registry ID");
        expect(LEGACY_UNIT==20 && BOTTLE_MB==10,"CEI ratio");
        for(int capacity:new int[]{0,1,7,500,1000,Integer.MAX_VALUE}){
            for(int raw:new int[]{-1,0,1,19,20,21,39,40,41,90,100,101,7195,20000,Integer.MAX_VALUE}){
                Tank t=new Tank(capacity);
                int whole=Math.max(0,Math.min(capacity,raw/20));
                int preview=deposit(t,raw,SIMULATE,false);
                expect(preview==whole*20 && t.qty==0,"deposit simulate");
                expect(deposit(t,raw,EXECUTE,true)==preview&&t.qty==whole,"deposit execute");
                if(whole>0)expect(t.type==XP&&t.bypass,"native XP or bypass");
                expect(withdraw(t,raw,SIMULATE,false,false).getAmount()==preview&&t.qty==whole,"withdraw simulate");
                expect(withdraw(t,raw,EXECUTE,true,false).getAmount()==preview&&t.qty==0,"round trip");
            }
        }
        Tank old=new Tank(1000);
        old.fill(new FluidStack(LEGACY,999),EXECUTE,false);
        expect(deposit(old,100,EXECUTE,false)==0&&old.qty==999,"no mixing");
        expect(withdraw(old,1200,SIMULATE,false,false).getAmount()==980&&old.qty==999,"legacy simulate");
        expect(withdraw(old,1200,EXECUTE,false,false).getAmount()==980&&old.qty==19,"legacy fallback");
        for(int u=1;u<=100;u++){
            Tank t=new Tank(100);
            deposit(t,2000,EXECUTE,false);
            expect(withdraw(t,u,EXECUTE,false,true).getAmount()==u&&t.qty==100-Math.ceilDiv(u,20),"mending charge");
        }
        ItemStack upgrade=new ItemStack();
        CustomData.update(DataComponents.CUSTOM_DATA,upgrade,n->n.putInt("other",721));
        long input=0,produced=0;
        var rng=new Random(122);
        for(int i=0;i<5000;i++){
            int units=i%29==0?Integer.MAX_VALUE:rng.nextInt(1,50001);
            input+=units;
            FluidStack result=convertLegacy(upgrade,new FluidStack(LEGACY,units));
            produced+=result.getAmount();
            var data=upgrade.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
            expect(produced*20+data.getInt(key)==input && data.getInt(key)==input%20,"migration conservation");
            expect(data.getInt("other")==721,"unrelated data");
            expect(result.isEmpty()||result.getFluid()==XP,"wrong migration fluid");
            expect(convertLegacy(upgrade,result)==result,"repeat migration");
        }
        for(var f:List.of(FluidStack.EMPTY,new FluidStack(LEGACY,200,true),new FluidStack(new Fluid("water"),860))){
            expect(convertLegacy(upgrade,f)==f,"unrelated/modified fluid");
        }
        for(int invalid:new int[]{-1,20,42}){
            CustomData.update(DataComponents.CUSTOM_DATA,upgrade,n->n.putInt(key,invalid));
            var f=new FluidStack(LEGACY,500);
            expect(convertLegacy(upgrade,f)==f,"invalid carry must not overwrite data");
        }
        System.out.printf("Isolated Workshop behavior OK. %,d assertions, including 5,000 migrations with in-memory dependencies.%n",checks);
    }
}
