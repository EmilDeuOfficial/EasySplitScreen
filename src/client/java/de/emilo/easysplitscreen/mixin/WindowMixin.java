package de.emilo.easysplitscreen.mixin;

import com.mojang.blaze3d.platform.Window;
import de.emilo.easysplitscreen.client.GuestClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Window.class)
public class WindowMixin {
	/** A guest loads out of sight and appears once it is in the world. */
	@Inject(method = "show", at = @At("HEAD"), cancellable = true)
	private void easysplitscreen$stayHidden(CallbackInfo info) {
		if (GuestClient.hidden()) {
			info.cancel();
		}
	}
}
