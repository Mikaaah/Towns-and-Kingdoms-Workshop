package nl.townsandkingdoms.core.market;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.blay09.mods.waystones.api.WaystoneDelegate;
import net.blay09.mods.waystones.core.InvalidWaystone;
import net.blay09.mods.waystones.block.entity.WaystoneBlockEntityBase.Live;
public class Check {
  private static final UUID ID=UUID.fromString("11111111-2222-3333-4444-555555555555"), WRONG=UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
  private static final BlockPos POS=new BlockPos(-2000,71,15999);
  private static final ServerLevel LEVEL=new ServerLevel();
  private static final ServerPlayer PLAYER=new ServerPlayer();
  private static final ShopEntry ENTRY=new ShopEntry(ID,WRONG,"Alice","minecraft:overworld",POS,"Market","","");
  private static WaystoneDelegate dest;
  private static int total;
  static TradeStoneEntity cold(Object id) {
      TradeStoneEntity t=new TradeStoneEntity(POS,new BlockState());
      CompoundTag nbt=new CompoundTag();
      nbt.putString("ShopName","Market");
      if(id instanceof UUID u) nbt.putUUID("UUID",u);
      if(id instanceof String s) nbt.putString("UUID",s);
      t.loadAdditional(nbt,null);
      t.setLevel(LEVEL);
      return t;
  }
  static void test(String name, BlockEntity stone, boolean should) {
      LEVEL.be=stone;
      boolean got=dest.isValid() && dest.isValidInLevel(LEVEL);
      if(got!=should)throw new AssertionError(name+": expected "+should+", got "+got);
      ++total;
      System.out.println("PASS "+name+" -> "+got);
  }
  public static void main(String[] args) throws Exception {
      boolean patched=args[0].equals("fixed");
      LEVEL.expected=POS;
      MarketData.DATA.put(ENTRY);
      var ctor=Class.forName("nl.townsandkingdoms.core.market.TradeService$1").getDeclaredConstructors()[0];
      ctor.setAccessible(true);
      dest=(WaystoneDelegate)ctor.newInstance(new Live(ID),ENTRY,PLAYER,ID);
      test("missing block",null,false);
      test("other block",new BlockEntity(),false);
      test("cold wrong UUID",cold(WRONG),false);
      test("cold missing UUID",cold(null),false);
      test("cold string in UUID field",cold(ID.toString()),false);
      TradeStoneEntity t=cold(ID);
      test("cold matching UUID",t,patched);
      test("same tick second request",t,patched);
      t.onLoad();
      test("after onLoad matching live UUID",t,true);
      t.actual=InvalidWaystone.INSTANCE;
      test("after onLoad invalidated",t,false);
      t=cold(ID);
      t.initialize=false;
      t.onLoad();
      test("after onLoad without proxy",t,false);
      CompoundTag extra=new CompoundTag(); extra.putUUID("UUID",ID);
      t.loadAdditional(extra,null);
      test("new tag on attached invalid stone",t,false);
      t=cold(WRONG);
      t.onLoad();
      test("loaded wrong UUID",t,false);
      t=cold(WRONG);
      t.actual=new Live(ID);
      test("live match beats stale saved mismatch",t,true);
      t=cold(ID);
      t.actual=new Live(WRONG);
      test("live mismatch beats stale saved match",t,false);
      t=cold(ID); t.setRemoved();
      test("cold removed",t,false);
      t=cold(ID); t.onLoad(); t.setRemoved();
      test("loaded removed",t,!patched);
      MarketData.DATA.shops.clear();
      test("unlisted cold shop",cold(ID),false);
      t=cold(ID); t.actual=new Live(ID);
      test("unlisted warm shop",t,false);
      System.out.println("PASS "+total+" checks ("+args[0]+")");
  }
}
