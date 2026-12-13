package net.zircon.mixin;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.encoding.StringEncoding;
import net.zircon.core.PacketStringEncoder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(StringEncoding.class)
public abstract class StringEncodingMixin {
	@Inject(method = "encode", at = @At("HEAD"), cancellable = true)
	private static void zircon$encodeDirect(ByteBuf buf, CharSequence string, int maxLength, CallbackInfo ci) {
		PacketStringEncoder.encode(buf, string, maxLength);
		ci.cancel();
	}
}
