package dev.lootclock.mixin;

import dev.lootclock.DespawnTimer;
import dev.lootclock.LootClockClient;
import dev.lootclock.LootClockConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.item.ItemEntity;

@Mixin(ItemEntityRenderer.class)
public class ItemEntityRendererMixin {
	/** Extra height so the label clears the bobbing item model. */
	@Unique
	private static final double LABEL_LIFT = 0.2;

	/** Reuses the vanilla name tag for the timer, so no custom rendering is needed. */
	@Inject(
			method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V",
			at = @At("TAIL")
	)
	private void lootclock$addTimer(ItemEntity item, ItemEntityRenderState state, float partialTicks, CallbackInfo info) {
		LootClockConfig config = LootClockClient.CONFIG;
		if (config.mode == LootClockConfig.Mode.OFF || !DespawnTimer.isCounting(item.getAge())) return;

		int remaining = DespawnTimer.remainingTicks(item.getAge());
		if (DespawnTimer.isBlinkedOff(remaining, config.blinkSeconds)) state.count = 0; // draws no item model

		if (config.mode == LootClockConfig.Mode.WARNING
				&& remaining > config.warnSeconds * DespawnTimer.TICKS_PER_SECOND) return;
		if (!LootClockClient.TRACKER.isLabelled(item) || Minecraft.getInstance().gui.hud.isHidden()) return;

		String prefix = LootClockClient.TRACKER.isExact() ? "" : "~";
		Component timer = Component.literal(prefix + DespawnTimer.format(remaining))
				.withColor(DespawnTimer.color(remaining, config.warnSeconds, config.blinkSeconds));

		state.nameTag = state.nameTag == null
				? timer
				: Component.empty().append(state.nameTag).append(" ").append(timer);
		state.nameTagAttachment = item.getAttachments().get(EntityAttachment.NAME_TAG, 0, item.getYRot(partialTicks))
				.add(0, LABEL_LIFT, 0);
	}
}
