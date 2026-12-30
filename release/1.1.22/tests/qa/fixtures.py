"""Small in-memory boundary objects for testing the unmodified Workshop binary outside the game."""
fixtures={
'net.minecraft.resources.ResourceLocation':'''
public record ResourceLocation(String ns,String path){
 public static ResourceLocation fromNamespaceAndPath(String ns,String path){return new ResourceLocation(ns,path);}
 public String toString(){return ns+":"+path;}
}''',
'net.minecraft.world.level.material.Fluid':'''
public record Fluid(String name){}''',
'net.minecraft.core.DefaultedRegistry':'''
public interface DefaultedRegistry<T>{java.util.Optional<T> getOptional(net.minecraft.resources.ResourceLocation id);}''',
'net.minecraft.core.registries.BuiltInRegistries':'''
import net.minecraft.world.level.material.Fluid;
public class BuiltInRegistries {
 public static final Fluid CEI=new Fluid("create_enchantment_industry:experience");
 public static final net.minecraft.core.DefaultedRegistry<Fluid> FLUID=id->java.util.Optional.of(CEI).filter(f->f.name().equals(id.toString()));
}''',
'net.p3pp3rf1y.sophisticatedcore.init.ModFluids':'''
import net.minecraft.world.level.material.Fluid;
public class ModFluids {
 public static final Fluid LEGACY=new Fluid("sophisticatedcore:xp_still");
 public static final java.util.function.Supplier<Fluid> XP_STILL=()->LEGACY;
}''',
'net.neoforged.neoforge.fluids.capability.IFluidHandler':'''
public interface IFluidHandler {enum FluidAction{SIMULATE,EXECUTE}}''',
'net.p3pp3rf1y.sophisticatedcore.api.IStorageFluidHandler':'''
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.FluidStack;
public interface IStorageFluidHandler{
 int fill(FluidStack f,FluidAction a,boolean bypass);
 FluidStack drain(FluidStack f,FluidAction a,boolean bypass);
}''',
'net.minecraft.core.component.DataComponentPatch':'''
public record DataComponentPatch(boolean isEmpty){}''',
'net.minecraft.core.component.DataComponentType':'''
public interface DataComponentType<T>{}''',
'net.minecraft.core.component.DataComponents':'''
public class DataComponents{public static final DataComponentType<net.minecraft.world.item.component.CustomData> CUSTOM_DATA=new DataComponentType<>(){};}''',
'net.minecraft.nbt.CompoundTag':'''
public class CompoundTag{
 public final java.util.Map<String,Integer> map=new java.util.HashMap<>();
 public int getInt(String k){return map.getOrDefault(k,0);}
 public void putInt(String k,int v){map.put(k,v);}
 public void remove(String k){map.remove(k);}
 public CompoundTag copy(){var c=new CompoundTag(); c.map.putAll(map); return c;}
}''',
'net.minecraft.world.item.ItemStack':'''
import net.minecraft.core.component.DataComponentType;
public class ItemStack{
 public final java.util.Map<Object,Object> values=new java.util.HashMap<>();
 @SuppressWarnings("unchecked") public <T>T getOrDefault(DataComponentType<T> k,T d){return (T)values.getOrDefault(k,d);}
}''',
'net.minecraft.world.item.component.CustomData':'''
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
public record CustomData(CompoundTag tag){
 public static final CustomData EMPTY=new CustomData(new CompoundTag());
 public CompoundTag copyTag(){return tag.copy();}
 public static void update(DataComponentType<CustomData> k,ItemStack i,java.util.function.Consumer<CompoundTag> c){
  CompoundTag value=i.getOrDefault(k,EMPTY).copyTag();c.accept(value);i.values.put(k,new CustomData(value));
 }
}''',
'net.neoforged.neoforge.fluids.FluidStack':'''
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.world.level.material.Fluid;
public record FluidStack(Fluid getFluid,int getAmount,boolean tagged) {
 public static final FluidStack EMPTY=new FluidStack(null,0);
 public FluidStack(Fluid f,int n){this(f,n,false);}
 public FluidStack copyWithAmount(int n){return new FluidStack(getFluid,n,tagged);}
 public boolean isEmpty(){return getAmount<=0||getFluid==null;}
 public DataComponentPatch getComponentsPatch(){return new DataComponentPatch(!tagged);}
}'''
}
