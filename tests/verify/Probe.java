package dev.tnk.testing;
import com.mojang.authlib.GameProfile;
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
    public Probe(){
        NeoForge.EVENT_BUS.addListener(this::started); NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::onIncoming);
        NeoForge.EVENT_BUS.addListener(this::onPost);
    }
    void onIncoming(LivingIncomingDamageEvent e){ if(e.getEntity()==victim) original=e.getOriginalAmount(); }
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
        p.moveTo(0.5,90,0.5,0,0);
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
                m.moveTo(0.5,90,3.5,0,0);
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
            String key=mode.replace("mob_","").replace("apply_","");
            DamageSource ds=switch(mode){
                case "ars_spell", "ars_crush" -> com.hollingsworth.arsnouveau.api.util.DamageUtil.source(level,net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,ResourceLocation.parse("ars_nouveau:"+mode.substring(4))),player,player);
                case "invulnerable", "resistance", "absorbed" -> spells.get("irons_spellbooks").getDamageSource(player);
                case "arrow" -> level.damageSources().arrow(
                    new net.minecraft.world.entity.projectile.Arrow(level, player, new net.minecraft.world.item.ItemStack(
                    net.minecraft.world.item.Items.ARROW),null),player);
                case "melee" -> level.damageSources().playerAttack(player);
                case "indirect" -> level.damageSources().indirectMagic(player,player);
                case "thorns" -> level.damageSources().thorns(player);
                default -> spells.get(key).getDamageSource(mode.startsWith("mob_")?monster:player);
            };
            boolean ok=mode.startsWith("apply_")?DamageSources.applyDamage(victim,raw,ds):victim.hurt(ds,raw);
            String dmg=ds.typeHolder().unwrapKey().map(k->k.location().toString()).orElse("-");
            report(String.format(Locale.ROOT,"hit %s %s armor=%d raw=%d in=%.3f armorLoss=%.3f post=%.3f delta=%.3f hp=%.1f ok=%s type=%s",target,mode,victim.getArmorValue(),raw,original,armorLoss,after,hp-victim.getHealth(),hp,ok,dmg));
            rows++;
            if(target.equals("cataclysm:ender_guardian")&&raw==60&&mode.equals("irons_spellbooks")){
                original=after=armorLoss=Float.NaN;
                hp=victim.getHealth(); victim.invulnerableTime=0;
                ok=victim.hurt(ds,raw);
                report(String.format(Locale.ROOT,"spent %s %s armor=%d raw=%d in=%.3f armorLoss=%.3f post=%.3f delta=%.3f hp=%.1f ok=%s type=%s",target,mode,victim.getArmorValue(),raw,original,armorLoss,after,hp-victim.getHealth(),hp,ok,dmg));
            }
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
            monster.moveTo(0.5,90,0.5,0,0);
            register("irons_spellbooks","magic_missile");
            register("resonant_arcana","orbital_ray");
            register("legendary_spellbooks","annihilation_beam");
            register("cataclysm_spellbooks","abyssal_slash");
            var modes=new ArrayList<>(spells.keySet());
            modes.add("ars_spell"); modes.add("ars_crush"); modes.add("melee");
            modes.add("mob_irons_spellbooks");
            modes.add("indirect");
            modes.add("thorns");
            modes.add("arrow");
            for (String m : List.of("resistance","absorbed","invulnerable")) hit("minecraft:zombie",20,m,20);
            for (String m : spells.keySet()) modes.add("apply_"+m);
            for(String m: spells.keySet()) hit("minecraft:cow",20,m,20);
            for(int armor:new int[]{0,20,40})for(String mode:modes)hit("minecraft:zombie",armor,mode,20);
            for(String target:List.of("cataclysm:ignis","cataclysm:netherite_monstrosity","cataclysm:ender_guardian","legendary_monsters:cloud_golem","legendary_monsters:posessed_paladin","legendary_monsters:the_obliterator","legendary_monsters:warped_fungussus")){
                for(String mode:modes)for(int raw:new int[]{20,60})hit(target,-1,mode,raw);
            }
            report("COVERAGE");
            for (ResourceLocation loc : SpellRegistry.REGISTRY.keySet().stream().sorted().toList()) {
                if (!Set.of("irons_spellbooks","cataclysm_spellbooks","legendary_spellbooks","resonant_arcana").contains(loc.getNamespace())) continue;
                String name = loc.toString();
                spells.put(name, SpellRegistry.REGISTRY.get(loc));
                hit("minecraft:zombie",20,name,20);
                spells.remove(name);
            }
            report("PVP");
            for(String mode:spells.keySet())hit("pvp",20,mode,12);
            report("RANGE");
            player.moveTo(0.5,90,18.5,0,0);
            hit("cataclysm:ender_guardian",-1,"irons_spellbooks",60);
            player.moveTo(0.5,90,25.5,0,0);
            hit("cataclysm:ender_guardian",-1,"irons_spellbooks",60);
            player.moveTo(0.5,90,0.5,0,0);
            report("SCALED_1000");
            for(String target:List.of("cataclysm:ender_guardian","cataclysm:ignis","legendary_monsters:the_obliterator"))for(String mode:modes)hit(target,-2,mode,60);
            for(ServerLevel extra:e.getServer().getAllLevels()){
                if(!extra.dimension().location().getNamespace().equals("spiral_abyss"))continue;
                report("DIMENSION_PROBE "+extra.dimension().location());
                level=extra;
                level.getChunk(0,0);
                player=makePlayer("TNKAbyssTester");
                monster=EntityType.ZOMBIE.create(level);
                monster.moveTo(0.5,90,0.5,0,0);
                for(String mode:modes)hit("minecraft:zombie",40,mode,20);
                for(String mode:modes)hit("cataclysm:netherite_monstrosity",-2,mode,60);
            }
        }catch(Throwable t){failed("run",t);}
        finally{report("TNKPROBE_DONE rows="+rows+" errors="+errors);}
    }
}
