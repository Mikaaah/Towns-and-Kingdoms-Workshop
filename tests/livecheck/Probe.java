package dev.tnk.testing;
import com.mojang.authlib.GameProfile;
import io.redspace.ironsspellbooks.entity.spells.magic_missile.MagicMissileProjectile;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer.Reduction;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import java.util.*;

@Mod("tnkcombatprobe")
public final class Probe {
    LivingEntity victim;
    ServerPlayer player;
    ServerLevel level;
    Mob monster;
    float original, armorLoss, after;
    int rows, errors, traces;
    Map<String,AbstractSpell> spells = new LinkedHashMap<>();
    MagicMissileProjectile missile;
    String seen;
    void spawned(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e) {
        if(e.getEntity() instanceof MagicMissileProjectile shot) missile=shot;
    }
    public Probe(){
        NeoForge.EVENT_BUS.addListener(this::spawned);
        NeoForge.EVENT_BUS.addListener(this::started); NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::onIncoming);
        NeoForge.EVENT_BUS.addListener(this::onPost);
    }
    void onIncoming(LivingIncomingDamageEvent e){ if(e.getEntity()==victim) { original=e.getOriginalAmount(); seen=e.getSource().typeHolder().unwrapKey().orElseThrow().location()+" direct="+(e.getSource().getDirectEntity()==missile)+" player="+(e.getSource().getEntity()==player); } }
    void onPost(LivingDamageEvent.Post e){ if(e.getEntity()==victim){armorLoss=e.getReduction(Reduction.ARMOR);after=e.getNewDamage();} }
    static void report(String text){System.out.println("TNKPROBE "+text);}
    void failed(String key,Throwable t){errors++;report("FAIL "+key+" "+t);if(traces++<3)t.printStackTrace();}
    ServerPlayer makePlayer(String name){
        var profile=new GameProfile(UUID.randomUUID(),name);
        var p=new ServerPlayer(level.getServer(),level,profile,ClientInformation.createDefault());
        p.connection=new ServerGamePacketListenerImpl(level.getServer(),new Connection(PacketFlow.SERVERBOUND),p,CommonListenerCookie.createInitial(profile,false)){
            @Override public void send(Packet<?> packet){}
            @Override public void send(Packet<?> packet,PacketSendListener listener){}
        };
        p.moveTo(5.5,90,1.5,0,0);
        return p;
    }
    static void set(Mob m,String method,boolean value)throws Exception{
        try{m.getClass().getMethod(method,boolean.class).invoke(m,value);}catch(NoSuchMethodException ignored){}
    }
    void register(String namespace,String preferred){
        var keys=SpellRegistry.REGISTRY.keySet().stream().filter(k->k.getNamespace().equals(namespace)).sorted().toList();
        var key=keys.stream().filter(k->k.getPath().equals(preferred)).findFirst().orElse(keys.isEmpty()?null:keys.getFirst());
        report("spell="+key+" options="+keys.size());
        if(key!=null){ var sp=SpellRegistry.REGISTRY.get(key); spells.put(namespace,sp);report("source "+sp.getClass().getName()+" "+sp.getSpellResource()+" "+sp.getSchoolType().getDamageType().location()); }
    }
    void hit(String target, int armor, String mode, int raw){
        original=after=armorLoss=Float.NaN;
        try{
            if(target.equals("pvp")) {
                victim=makePlayer("TNKVic");
                var f=ServerPlayer.class.getDeclaredField("spawnInvulnerableTime"); f.setAccessible(true); f.setInt(victim,0);
            }
            else {
                Mob m=(Mob)BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(target)).orElseThrow().create(level);
                victim=m;
                m.moveTo(5.5,90,9.5,0,0);
                m.setNoAi(true);
                if(armor>=0 || armor==-2){
                    m.getAttribute(Attributes.MAX_HEALTH).removeModifiers();
                    m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
                }
                m.setHealth(m.getMaxHealth());
                set(m,"setIsAwaken",true); set(m,"setAwakened",true); set(m,"setSleep",false); set(m,"setIsShield",false); set(m,"setShowShield",false);
                m.getRandom().setSeed(1463891124L);
                if(!level.addFreshEntity(m))throw new IllegalStateException("join rejected");
                m.tickCount=200;
            }
            if(armor>=0){
                var armorAttr=victim.getAttribute(Attributes.ARMOR);
                armorAttr.removeModifiers();
                armorAttr.setBaseValue(armor);
                victim.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
            }
            if(mode.equals("invulnerable")) victim.setInvulnerable(true);
            if(mode.equals("resistance")) victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 100, 4));
            if(mode.equals("absorbed")) {
                victim.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(100);
                victim.setAbsorptionAmount(80);
            }
            victim.invulnerableTime=0;
            for (LivingEntity actor : List.of(player,victim,monster)) {
                actor.getRandom().setSeed(1463891124L);
                for (var k : List.of(dev.shadowsoffire.apothic_attributes.api.ALObjects.Attributes.CRIT_CHANCE,
                                     dev.shadowsoffire.apothic_attributes.api.ALObjects.Attributes.DODGE_CHANCE)) {
                    var attr=actor.getAttribute(k);
                    if (attr!=null) {attr.removeModifiers();attr.setBaseValue(0.0);}
                }
            }
            float hp=victim.getHealth();
            missile=null; seen=null;
            player.moveTo(5.5,90,1.5,0,0);
            if(target.contains("monstrosity")) {
                victim.setNoGravity(true);
                ((Mob)victim).setNoAi(false); for(int t=0;t<3;t++){victim.tickCount++;victim.tick();}
                Entity head=(Entity)victim.getClass().getField("headPart").get(victim);
                var center=(head.getY()<80?victim:head).getBoundingBox().getCenter();
                report("head="+head.getBoundingBox()+" body="+victim.getBoundingBox()+" pick="+victim.isPickable());
                player.moveTo(center.x, center.y-player.getEyeHeight(),1.5,0,0);
            }
            var power=player.getAttribute(AttributeRegistry.SPELL_POWER);
            power.removeModifiers(); power.setBaseValue(raw);
            var spell=spells.get("irons_spellbooks");
            spell.onCast(level,10,player,CastSource.SPELLBOOK,MagicData.getPlayerMagicData(player));
            if(missile==null) throw new IllegalStateException("no missile");
            float dmg=missile.getDamage();
            int flight=0;
            while(!missile.isRemoved() && flight<8) { missile.tick(); flight++; }
            report(String.format(Locale.ROOT,"live %s target=%s armor=%d power=%.2f level=10 missile=%.3f ticks=%d in=%.3f armorLoss=%.3f post=%.3f delta=%.3f hp=%.1f type=%s",level.dimension().location(),target,victim.getArmorValue(),power.getValue(),dmg,flight,original,armorLoss,after,hp-victim.getHealth(),hp,seen));
            if(!missile.isRemoved())missile.discard();
            if(seen==null) throw new IllegalStateException("no damage event");
            rows++;
        }catch(Throwable t){failed(target+"/"+mode,t);}
        finally{
            if(victim instanceof Mob m)m.discard();
            victim=null;
        }
    }
    int ticks=-1;
    void started(ServerStartedEvent e){ticks=0;}
    void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e){
        if(ticks<0||++ticks!=5) return;
        ticks=-1;
        try{io.redspace.ironsspellbooks.api.config.SpellConfigManager.onDatapackSync(new net.neoforged.neoforge.event.OnDatapackSyncEvent(e.getServer().getPlayerList(),null));}catch(Throwable t){report("spellconfig "+t);}
        try{
            level=e.getServer().overworld();
            level.getChunk(0,0);
            player=makePlayer("TNKProbe");
            monster=EntityType.ZOMBIE.create(level);
            monster.moveTo(5.5,90,1.5,0,0);
            register("irons_spellbooks","magic_missile");
            for(int power : new int[]{1,3,6}) {
                hit("minecraft:zombie",40,"magic_missile",power);
                for(String id : List.of("cataclysm:ignis","cataclysm:ender_guardian","cataclysm:netherite_monstrosity","legendary_monsters:cloud_golem","legendary_monsters:posessed_paladin","legendary_monsters:the_obliterator"))hit(id,-1,"magic_missile",power);
            }
            for(ServerLevel extra:e.getServer().getAllLevels()){
                if(!extra.dimension().location().getNamespace().equals("spiral_abyss"))continue;
                level=extra;
                level.getChunk(0,0);
                player=makePlayer("TNKAbyssTester");
                monster=EntityType.ZOMBIE.create(level);
                for(int power : new int[]{1,3,6})hit("minecraft:zombie",40,"magic_missile",power);
            }
        }catch(Throwable t){failed("run",t);}
        finally{report("TNKPROBE_DONE rows="+rows+" errors="+errors);}
    }
}
