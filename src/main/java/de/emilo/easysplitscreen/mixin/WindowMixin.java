package de.emilo.easysplitscreen.mixin;

import com.mojang.blaze3d.platform.Window;
import de.emilo.easysplitscreen.client.GuestClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if <26.4 {
/*import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?}
//? if <26.3 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.lwjgl.glfw.GLFW;
*///?} else if <26.4 {
/*import com.mojang.renderpearl.api.device.GpuBackend;
import org.lwjgl.sdl.SDLVideo;
*///?}

/** A guest loads out of sight and appears once it is told to. Each generation creates its window differently. */
@Mixin(Window.class)
public class WindowMixin {
	//? if >=26.4 {
	@Inject(method = "show", at = @At("HEAD"), cancellable = true)
	private void easysplitscreen$stayHidden(CallbackInfo info) {
		if (GuestClient.hidden()) {
			info.cancel();
		}
	}
	//?} else if >=26.3 {
	/*@Inject(method = "createWindow", at = @At("RETURN"))
	private void easysplitscreen$stayHidden(GpuBackend backend, int width, int height, String title, CallbackInfoReturnable<Long> info) {
		if (GuestClient.hidden()) {
			SDLVideo.SDL_HideWindow(info.getReturnValue());
		}
	}
	*///?} else if >=26.1 {
	/*@WrapOperation(method = "createGlfwWindow", at = @At(value = "INVOKE",
			target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow(IILjava/lang/CharSequence;JJ)J"))
	private static long easysplitscreen$stayHidden(int width, int height, CharSequence title, long monitor, long share,
			Operation<Long> create) {
		if (GuestClient.hidden()) {
			GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
		}

		return create.call(width, height, title, monitor, share);
	}
	*///?} else {
	/*@WrapOperation(method = "<init>", at = @At(value = "INVOKE",
			target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow(IILjava/lang/CharSequence;JJ)J"))
	private long easysplitscreen$stayHidden(int width, int height, CharSequence title, long monitor, long share,
			Operation<Long> create) {
		if (GuestClient.hidden()) {
			GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
		}

		return create.call(width, height, title, monitor, share);
	}
	*///?}
}
