package de.emilo.easysplitscreen.mixin;

import de.emilo.easysplitscreen.guest.GuestAccess;
import java.net.InetAddress;
import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(IntegratedServer.class)
public class IntegratedServerMixin {
	/** When the mod opens the world itself, the guest is the only one who has to reach it. */
	//? if >=26.2 {
	@ModifyArg(method = "publishServer(Lnet/minecraft/server/MinecraftServer$MultiplayerScope;I)Z", at = @At(value = "INVOKE",
	//?} else {
	/*@ModifyArg(method = "publishServer(Lnet/minecraft/world/level/GameType;ZI)Z", at = @At(value = "INVOKE",
	*///?}
			target = "Lnet/minecraft/server/network/ServerConnectionListener;startTcpServerListener(Ljava/net/InetAddress;I)V"), index = 0)
	private InetAddress easysplitscreen$bindAddress(InetAddress address) {
		return GuestAccess.loopbackOnly() ? InetAddress.getLoopbackAddress() : address;
	}
}
