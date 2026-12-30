package nl.townsandkingdoms.core.compat.xp;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageFluidHandler;
import net.p3pp3rf1y.sophisticatedcore.init.ModFluids;

/** Sophisticated's callers do their accounting in twentieths of an XP point.
 *  Only native Enchantment Industry fluid crosses the new tank boundary. */
public final class ExperienceBridge {
    private ExperienceBridge() {}

    public static final int BOTTLE_MB = 10;
    public static final int LEGACY_UNIT = 20;
    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("create_enchantment_industry", "experience");

    // Defer lookup until gameplay. The mixin plugin loads before fluid registration.
    private static final class Holder {
        static final Fluid XP = BuiltInRegistries.FLUID.getOptional(ID)
                .orElseThrow(() -> new IllegalStateException("Missing liquid experience " + ID));
    }

    public static Fluid nativeXp() {
        return Holder.XP;
    }

    public static int deposit(IStorageFluidHandler tank, int oldUnits, FluidAction action, boolean bypass) {
        int whole = oldUnits / LEGACY_UNIT;
        if (whole <= 0) return 0;
        int filled = tank.fill(new FluidStack(nativeXp(), whole), action, bypass);
        return Math.clamp(filled, 0, whole) * LEGACY_UNIT;
    }

    // Only the amount of the returned stack is read by the XP pump.
    public static FluidStack withdraw(IStorageFluidHandler tank, int oldUnits,
                                      FluidAction action, boolean bypass, boolean mend) {
        if (oldUnits <= 0) return FluidStack.EMPTY;
        int wanted = mend ? Math.ceilDiv(oldUnits, LEGACY_UNIT) : oldUnits / LEGACY_UNIT;
        if (wanted <= 0) return FluidStack.EMPTY;
        FluidStack result = tank.drain(new FluidStack(nativeXp(), wanted), action, bypass);
        Fluid old = ModFluids.XP_STILL.get();
        if (!result.isEmpty()) {
            // A final fractional mending point costs a whole mB, but never over-repairs.
            int units = (int)Math.min((long)oldUnits, (long)result.getAmount() * LEGACY_UNIT);
            return new FluidStack(old, units);
        }
        // An older tank may not have received its first server tick yet.
        FluidStack request = new FluidStack(old, oldUnits);
        int available = tank.drain(request, FluidAction.SIMULATE, bypass).getAmount();
        int units = mend ? available : (available / LEGACY_UNIT) * LEGACY_UNIT;
        return units <= 0 ? FluidStack.EMPTY : tank.drain(request.copyWithAmount(units), action, bypass);
    }

    /** Preserve any fractional XP on this specific tank item until more legacy fluid arrives. */
    public static FluidStack convertLegacy(ItemStack upgrade, FluidStack contents) {
        if (contents.isEmpty() || contents.getFluid() != ModFluids.XP_STILL.get()
                || !contents.getComponentsPatch().isEmpty()) return contents;
        final String key = "tnk_xp_bridge_remainder";
        int prior = upgrade.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(key);
        if (prior < 0 || prior >= LEGACY_UNIT) return contents;
        long total = (long)contents.getAmount() + prior;
        int remainder = (int)(total % LEGACY_UNIT);
        int points = (int)(total / LEGACY_UNIT);
        FluidStack converted = points == 0 ? FluidStack.EMPTY : new FluidStack(nativeXp(), points);
        if (remainder != prior) {
            CustomData.update(DataComponents.CUSTOM_DATA, upgrade, data -> {
                if (remainder == 0) data.remove(key);
                else data.putInt(key, remainder);
            });
        }
        return converted;
    }
}
