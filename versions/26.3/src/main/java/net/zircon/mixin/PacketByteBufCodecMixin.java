package net.zircon.mixin;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.zircon.core.PacketByteBufCodecUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.BitSet;

@Mixin(FriendlyByteBuf.class)
public abstract class PacketByteBufCodecMixin {
	@Shadow
	@Final
	private ByteBuf source;

	@Inject(method = "writeBitSet(Ljava/util/BitSet;)V", at = @At("HEAD"), cancellable = true)
	private void zircon$writeBitSetDirect(BitSet bitSet, CallbackInfo ci) {
		PacketByteBufCodecUtil.writeBitSet(this.source, bitSet);
		ci.cancel();
	}

	@Inject(method = "writeFixedBitSet(Ljava/util/BitSet;I)V", at = @At("HEAD"), cancellable = true)
	private void zircon$writeFixedBitSetDirect(BitSet bitSet, int size, CallbackInfo ci) {
		PacketByteBufCodecUtil.writeFixedBitSet(this.source, bitSet, size);
		ci.cancel();
	}

	@Inject(method = "readFixedBitSet(I)Ljava/util/BitSet;", at = @At("HEAD"), cancellable = true)
	private void zircon$readSmallFixedBitSetDirect(int size, CallbackInfoReturnable<BitSet> cir) {
		if (size >= 0 && size <= 64) {
			cir.setReturnValue(PacketByteBufCodecUtil.readSmallFixedBitSet(this.source, size));
		}
	}

	@Inject(method = "writeLongArray([J)Lnet/minecraft/network/FriendlyByteBuf;", at = @At("HEAD"), cancellable = true)
	private void zircon$writeLongArrayDirect(long[] array, CallbackInfoReturnable<FriendlyByteBuf> cir) {
		PacketByteBufCodecUtil.writeLongArray(this.source, array);
		cir.setReturnValue((FriendlyByteBuf) (Object) this);
	}

	@Inject(method = "writeFixedSizeLongArray(Lio/netty/buffer/ByteBuf;[J)V", at = @At("HEAD"), cancellable = true)
	private static void zircon$writeFixedSizeLongArrayDirect(ByteBuf buf, long[] array, CallbackInfo ci) {
		PacketByteBufCodecUtil.writeFixedSizeLongArray(buf, array);
		ci.cancel();
	}
}
