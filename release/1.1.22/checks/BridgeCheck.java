package dev.tnk.checks;

import java.util.concurrent.atomic.AtomicReference;
import nl.townsandkingdoms.core.compat.xp.ExperienceBridge;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageFluidHandler;
import net.p3pp3rf1y.sophisticatedcore.init.ModFluids;
import net.p3pp3rf1y.sophisticatedcore.upgrades.tank.TankContainerHandler;
import net.p3pp3rf1y.sophisticatedcore.util.FluidTooltipHelper;
import net.p3pp3rf1y.sophisticatedcore.util.XpHelper;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.*;

@Mod("smoketest")
public class BridgeCheck {
    public BridgeCheck(IEventBus bus) { bus.addListener(this::check); }
    static int checks;
    static void expect(boolean b, String name) {
        if (!b) throw new AssertionError("TNK CHECK FAILED "+name);
        ++checks;
    }
    static final class Tank extends FluidTank implements IStorageFluidHandler {
        Tank(int capacity) { super(capacity); }
        @Override public ItemStack getContainer(){ return ItemStack.EMPTY; }
        @Override public int fill(FluidStack f, FluidAction a, boolean bypass) {return fill(f,a);}
        @Override public FluidStack drain(int n, FluidAction a, boolean bypass) {return drain(n,a);}
        @Override public FluidStack drain(FluidStack f, FluidAction a, boolean bypass) {return drain(f,a);}
        @Override public FluidStack drain(TagKey<Fluid> tag, int n, FluidAction a, boolean bypass) {throw new AssertionError();}
    }
    static class Bottles extends TankContainerHandler {
        final Tank tank;
        Bottles(Tank tank){super(new ItemStackHandler(4)); this.tank=tank;}
        @Override public FluidStack getContents(){return tank.getFluid();}
        @Override public int getTankCapacity(){return tank.getCapacity();}
        @Override public int fill(FluidStack r, FluidAction a, boolean bypass){return tank.fill(r,a);}
        @Override public FluidStack drain(int n, FluidAction a, boolean bypass){return tank.drain(n,a);}
        ItemStack swap(ItemStack input) {
            var ref=new AtomicReference<>(input);
            interactWithCursorStack(input, ref::set);
            return ref.get();
        }
    }
    void check(GatherDataEvent event) {
        Fluid xp=ExperienceBridge.nativeXp(), legacy=ModFluids.XP_STILL.get();
        expect(BuiltInRegistries.FLUID.getKey(xp).toString().equals("create_enchantment_industry:experience"),"registered fluid");
        expect(xp!=legacy && xp!=Fluids.EMPTY, "different fluids");
        System.out.println("TNK TEST native XP registered");
        for (int n : new int[]{1,2,7,10,19,20,21,50,100,500,1000,2500,10000}) {
            Tank tank = new Tank(1000);
            int raw=XpHelper.wholeExperienceToLiquid(n);
            int allowed=Math.min(n,1000);
            int preview=ExperienceBridge.deposit(tank,raw,SIMULATE,false);
            expect(preview==allowed*20 && tank.isEmpty(),"safe simulation");
            int put=ExperienceBridge.deposit(tank,raw,EXECUTE,false);
            expect(put==preview && tank.getFluid().getFluid()==xp && tank.getFluidAmount()==allowed,"native amounts");
            expect(ExperienceBridge.withdraw(tank,raw,SIMULATE,true,false).getAmount()==put && tank.getFluidAmount()==allowed,"safe withdrawal preview");
            expect(XpHelper.liquidToExperience(ExperienceBridge.withdraw(tank,raw,EXECUTE,true,false).getAmount())==allowed && tank.isEmpty(),"round trip");
        }
        Tank old = new Tank(1000);
        old.fill(new FluidStack(legacy,999),EXECUTE);
        expect(ExperienceBridge.withdraw(old,2000,EXECUTE,false,false).getAmount()==980 && old.getFluidAmount()==19,"legacy whole withdrawal");
        expect(ExperienceBridge.deposit(old,20,EXECUTE,false)==0,"do not mix");
        ItemStack upgrade=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("sophisticatedbackpacks:tank_upgrade")));
        expect(!upgrade.isEmpty(),"tank upgrade in registry");
        CustomData.update(DataComponents.CUSTOM_DATA,upgrade,c->c.putString("untouched","yes"));
        FluidStack migrated=ExperienceBridge.convertLegacy(upgrade,new FluidStack(legacy,1000));
        expect(migrated.getFluid()==xp && migrated.getAmount()==50,"legacy migration");
        expect(ExperienceBridge.convertLegacy(upgrade,migrated)==migrated,"no reconversion");
        expect(ExperienceBridge.convertLegacy(upgrade,new FluidStack(legacy,19)).isEmpty(),"old residue");
        expect(ExperienceBridge.convertLegacy(upgrade,new FluidStack(legacy,1)).getAmount()==1,"residue recovery");
        expect(upgrade.get(DataComponents.CUSTOM_DATA).copyTag().getString("untouched").equals("yes"),"preserve NBT");
        long oldSum=0,newSum=0;
        for(int i=1;i<=2000;i++){
            int oldAmount=(i*3571)%11999 + 1;
            oldSum+=oldAmount;
            newSum+=ExperienceBridge.convertLegacy(upgrade,new FluidStack(legacy,oldAmount)).getAmount();
            expect(newSum*20+upgrade.get(DataComponents.CUSTOM_DATA).copyTag().getInt("tnk_xp_bridge_remainder")==oldSum, "exact XP accounting");
        }
        Tank real=new Tank(1000);
        expect(ExperienceBridge.deposit(real,19,EXECUTE,false)==0 && real.isEmpty(),"fractional cooking");
        expect(ExperienceBridge.deposit(real,39,EXECUTE,false)==20 && real.getFluidAmount()==1,"whole cooking");
        expect(ExperienceBridge.withdraw(real,10,EXECUTE,false,true).getAmount()==10 && real.isEmpty(),"mending");
        FluidStack water=new FluidStack(Fluids.WATER,250);
        expect(ExperienceBridge.convertLegacy(upgrade,water)==water,"unrelated migration");
        System.out.println("TNK TEST transfers, mending, fractions, migration passed");
        Bottles b=new Bottles(real);
        ItemStack empty=b.swap(new ItemStack(Items.EXPERIENCE_BOTTLE));
        expect(empty.is(Items.GLASS_BOTTLE) && real.getFluid().getFluid()==xp && real.getFluidAmount()==10, "drain XP bottle");
        expect(b.swap(empty).is(Items.EXPERIENCE_BOTTLE) && real.isEmpty(),"fill XP bottle");
        real.fill(new FluidStack(xp,9),EXECUTE);
        expect(b.swap(new ItemStack(Items.GLASS_BOTTLE)).is(Items.GLASS_BOTTLE) && real.getFluidAmount()==9,"avoid undercharged bottle");
        real.drain(9,EXECUTE);
        real.fill(water,EXECUTE);
        expect(b.swap(new ItemStack(Items.GLASS_BOTTLE)).is(Items.POTION) && real.isEmpty(),"water bottle");
        System.out.println("TNK TEST bottle round trip passed");
        expect(FluidTooltipHelper.isExperience(new FluidStack(xp,160)), "recognize CEI");
        expect(FluidTooltipHelper.formatAmount(new FluidStack(xp,160),160).equals(String.format("%.1f",10.0)), "tooltip = 10 levels");
        System.out.println("TNK TEST PASS "+checks+" assertions");
    }
}
