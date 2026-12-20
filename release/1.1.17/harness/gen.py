"""Generate lightweight stand-ins for dependencies, with the Waystones lifecycle split between NBT read and onLoad. Workshop classes under test come from the supplied jars."""
from pathlib import Path
out=Path('gen')
def cls(name,body):
    p=out/(name.replace('.','/')+'.java')
    p.parent.mkdir(parents=True,exist_ok=True)
    package,short=name.rsplit('.',1)
    if body.startswith('{'): body='public class '+short+' '+body
    p.write_text(f'package {package};\n'+body+'\n')
def pack(package):
    return lambda n,b="{}": cls(package+'.'+n, b)
mc=pack('net.minecraft')
mc('core.BlockPos','public record BlockPos(int x,int y,int z){public BlockPos below(){return new BlockPos(x,y-1,z);}}')
mc('core.HolderLookup','public interface HolderLookup { interface Provider{} }')
mc('core.component.DataComponentType')
mc('core.component.DataComponentMap','public interface DataComponentMap {class Builder{}}')
mc('world.entity.LivingEntity')
mc('world.entity.player.Player','public class Player extends net.minecraft.world.entity.LivingEntity {}')
mc('world.level.ServerLevelAccessor','public interface ServerLevelAccessor {}')
mc('server.MinecraftServer')
mc('server.level.ServerPlayer', 'public class ServerPlayer extends net.minecraft.world.entity.player.Player {public final net.minecraft.server.MinecraftServer server=new net.minecraft.server.MinecraftServer();}')
mc('network.chat.Component','public interface Component {String getString();}')
mc('network.chat.MutableComponent','public class MutableComponent implements Component {public String getString(){return "Shop";}}')
mc('resources.ResourceLocation','public record ResourceLocation(String name) {public String toString(){return name;}}')
mc('resources.ResourceKey','public record ResourceKey(ResourceLocation location) {}')
mc('world.level.Level','''{
    public boolean isClientSide;
    public net.minecraft.server.MinecraftServer getServer(){return new net.minecraft.server.MinecraftServer();}
    public net.minecraft.resources.ResourceKey dimension(){return new net.minecraft.resources.ResourceKey(new net.minecraft.resources.ResourceLocation("minecraft:overworld"));}
}''')
mc('server.level.ServerLevel','''
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
public class ServerLevel extends net.minecraft.world.level.Level {
  public BlockEntity be;
  public BlockPos expected;
  public BlockEntity getBlockEntity(BlockPos pos){if(!pos.equals(expected)) throw new AssertionError("Wrong block");return be;}
}''')
mc('world.level.block.entity.BlockEntityType')
mc('world.level.block.entity.BlockEntity','''
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
public class BlockEntity {
  protected Level level;
  protected BlockPos worldPosition;
  protected BlockState state;
  public boolean removed;
  public boolean hasLevel(){return level!=null;}
  public Level getLevel(){return level;}
  public void setLevel(Level l){level=l;}
  public boolean isRemoved(){return removed;}
  public void setRemoved(){removed=true;}
  public BlockPos getBlockPos(){return worldPosition;}
  public BlockState getBlockState(){return state;}
  public interface DataComponentInput{}
}''')
mc('world.level.block.state.properties.DoubleBlockHalf','public enum DoubleBlockHalf {LOWER,UPPER}')
mc('world.level.block.state.properties.Property')
mc('world.level.block.state.properties.EnumProperty','public class EnumProperty extends Property{}')
mc('world.level.block.state.BlockState','''{
  public Comparable<?> getValue(net.minecraft.world.level.block.state.properties.Property key){ return net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER; }
}''')
mc('nbt.CompoundTag','''{
  public final java.util.Map<String,Object> data=new java.util.HashMap<>();
  public boolean hasUUID(String k){return data.get(k) instanceof java.util.UUID;}
  public java.util.UUID getUUID(String k){if (!hasUUID(k)) throw new IllegalStateException(k);return (java.util.UUID) data.get(k);}
  public void putUUID(String k,java.util.UUID v){data.put(k,v);}
  public String getString(String k){return data.get(k) instanceof String s ? s : "";}
  public void putString(String k,String v){data.put(k,v);}
  public boolean contains(String k){return data.containsKey(k);}
}''')
ws=pack('net.blay09.mods.waystones')
ws('api.Waystone','''public interface Waystone {
   boolean isValid();
   java.util.UUID getWaystoneUid();
   default java.util.UUID getOwnerUid(){return null;}
   default String getOwnerUsername(){return "Alice";}
   default boolean isTransient(){return false;}
   default net.minecraft.network.chat.Component getName(){return ()->"Shop";}
}''')
ws('api.MutableWaystone','public interface MutableWaystone extends Waystone {void setPos(net.minecraft.core.BlockPos pos);}')
ws('api.WaystoneDelegate','''public abstract class WaystoneDelegate implements Waystone {
  protected final Waystone delegate;
  public WaystoneDelegate(Waystone delegate){this.delegate=delegate;}
  public java.util.UUID getWaystoneUid(){return delegate.getWaystoneUid();}
  public abstract boolean isValidInLevel(net.minecraft.server.level.ServerLevel level);
}''')
ws('api.WaystoneOrigin')
ws('api.TeleportDestination')
ws('core.InvalidWaystone','''public enum InvalidWaystone implements net.blay09.mods.waystones.api.Waystone {
   INSTANCE;
   public boolean isValid(){return false;}
   public java.util.UUID getWaystoneUid(){throw new AssertionError("Invalid live ID accessed");}
}''')
ws('core.WaystoneManagerImpl','''{
  public static WaystoneManagerImpl get(net.minecraft.server.MinecraftServer server){return new WaystoneManagerImpl();}
  public void updateWaystone(net.blay09.mods.waystones.api.Waystone w){}
}''')
ws('block.entity.WaystoneBlockEntityBase','''
import net.blay09.mods.waystones.api.*;
import net.blay09.mods.waystones.core.InvalidWaystone;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import java.util.UUID;
public class WaystoneBlockEntityBase extends BlockEntity {
   public static record Live(UUID id) implements MutableWaystone {
        public boolean isValid(){return true;}
        public UUID getWaystoneUid(){return id;}
        public void setPos(BlockPos pos){}
   }
   public Waystone actual=InvalidWaystone.INSTANCE;
   public boolean initialize=true;
   private UUID saved;
   public WaystoneBlockEntityBase(BlockEntityType type,BlockPos pos,BlockState st){worldPosition=pos;state=st;}
   public void loadAdditional(CompoundTag t, HolderLookup.Provider reg){if(t.hasUUID("UUID"))saved=t.getUUID("UUID");}
   public void onLoad(){if(initialize && saved!=null) actual=new Live(saved);}
   public Waystone getWaystone(){return actual;}
}''')
cls('net.neoforged.neoforge.registries.DeferredHolder','{public Object get(){return new net.minecraft.world.level.block.entity.BlockEntityType();}}')
market=pack('nl.townsandkingdoms.core.market')
market('TradeMarket','''
import net.neoforged.neoforge.registries.DeferredHolder;
public class TradeMarket {public static final DeferredHolder ENTITY=new DeferredHolder();}''')
market('TradeStoneBlock','''
import net.minecraft.world.level.block.state.properties.EnumProperty;
public class TradeStoneBlock {public static final EnumProperty HALF=new EnumProperty();}''')
market('MarketData','''{
  static final MarketData DATA=new MarketData();
  public final java.util.Map<java.util.UUID,ShopEntry> shops=new java.util.HashMap<>();
  public static MarketData get(net.minecraft.server.MinecraftServer s){return DATA;}
  public void put(ShopEntry entry){shops.put(entry.id(),entry);}
}''')
