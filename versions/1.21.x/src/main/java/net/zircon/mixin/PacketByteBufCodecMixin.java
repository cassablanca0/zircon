package net.zircon.mixin;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.PacketByteBuf;
import net.zircon.core.PacketByteBufCodecUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.BitSet;

@Mixin(PacketByteBuf.class)
public abstract class PacketByteBufCodecMixin {
	@Shadow
	@Final
	private ByteBuf parent;

	@Inject(method = "writeBitSet(Ljava/util/BitSet;)V", at = @At("HEAD"), cancellable = true)
	private void zircon$writeBitSetDirect(BitSet bitSet, CallbackInfo ci) {
		PacketByteBufCodecUtil.writeBitSet(this.parent, bitSet);
		ci.cancel();
	}

	@Inject(method = "writeBitSet(Ljava/util/BitSet;I)V", at = @At("HEAD"), cancellable = true)
	private void zircon$writeFixedBitSetDirect(BitSet bitSet, int size, CallbackInfo ci) {
		PacketByteBufCodecUtil.writeFixedBitSet(this.parent, bitSet, size);
		ci.cancel();
	}

	@Inject(method = "readBitSet(I)Ljava/util/BitSet;", at = @At("HEAD"), cancellable = true)
	private void zircon$readSmallFixedBitSetDirect(int size, CallbackInfoReturnable<BitSet> cir) {
		if (size >= 0 && size <= 64) {
			cir.setReturnValue(PacketByteBufCodecUtil.readSmallFixedBitSet(this.parent, size));
		}
	}

	@Inject(method = "writeLongArray([J)Lnet/minecraft/network/PacketByteBuf;", at = @At("HEAD"), cancellable = true)
	private void zircon$writeLongArrayDirect(long[] array, CallbackInfoReturnable<PacketByteBuf> cir) {
		PacketByteBufCodecUtil.writeLongArray(this.parent, array);
		cir.setReturnValue((PacketByteBuf) (Object) this);
	}
}
