package dev.lootclock.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.Options;

@Mixin(Options.class)
public interface OptionsAccessor {
	/** The view distance last announced by the server. */
	@Accessor("serverRenderDistance")
	int lootclock$getServerRenderDistance();
}
