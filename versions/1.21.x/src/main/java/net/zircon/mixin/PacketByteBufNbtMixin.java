package net.zircon.mixin;

import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.EncoderException;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtEnd;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.network.PacketByteBuf;
import net.zircon.core.DirectByteBufDataInput;
import net.zircon.core.DirectByteBufDataOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.IOException;

@Mixin(PacketByteBuf.class)
public abstract class PacketByteBufNbtMixin {
	@Unique
	private static final ThreadLocal<DirectByteBufDataOutput> ZIRCON_NBT_OUT =
		ThreadLocal.withInitial(DirectByteBufDataOutput::new);

	@Unique
	private static final ThreadLocal<DirectByteBufDataInput> ZIRCON_NBT_IN =
		ThreadLocal.withInitial(DirectByteBufDataInput::new);

	@Inject(method = "writeNbt(Lio/netty/buffer/ByteBuf;Lnet/minecraft/nbt/NbtElement;)V", at = @At("HEAD"), cancellable = true)
	private static void zircon$writeNbtDirect(ByteBuf buf, NbtElement nbt, CallbackInfo ci) {
		if (nbt == null) {
			nbt = NbtEnd.INSTANCE;
		}
		DirectByteBufDataOutput out = ZIRCON_NBT_OUT.get();
		ByteBuf previous = out.swap(buf);
		try {
			NbtIo.writeForPacket(nbt, out);
		} catch (IOException e) {
			throw new EncoderException(e);
		} finally {
			out.reset(previous);
		}
		ci.cancel();
	}

	@Inject(method = "readNbt(Lio/netty/buffer/ByteBuf;Lnet/minecraft/nbt/NbtSizeTracker;)Lnet/minecraft/nbt/NbtElement;", at = @At("HEAD"), cancellable = true)
	private static void zircon$readNbtDirect(ByteBuf buf, NbtSizeTracker sizeTracker, CallbackInfoReturnable<NbtElement> cir) {
		DirectByteBufDataInput in = ZIRCON_NBT_IN.get();
		ByteBuf previous = in.swap(buf);
		try {
			NbtElement nbt = NbtIo.read(in, sizeTracker);
			cir.setReturnValue(nbt.getType() == NbtElement.END_TYPE ? null : nbt);
		} catch (IOException e) {
			throw new EncoderException(e);
		} finally {
			in.reset(previous);
		}
	}
}
