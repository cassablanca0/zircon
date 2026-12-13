package net.zircon.mixin;

import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.EncoderException;
import net.minecraft.nbt.EndTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.zircon.core.DirectByteBufDataInput;
import net.zircon.core.DirectByteBufDataOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.IOException;

@Mixin(FriendlyByteBuf.class)
public abstract class PacketByteBufNbtMixin {
	@Unique
	private static final ThreadLocal<DirectByteBufDataOutput> ZIRCON_NBT_OUT =
		ThreadLocal.withInitial(DirectByteBufDataOutput::new);

	@Unique
	private static final ThreadLocal<DirectByteBufDataInput> ZIRCON_NBT_IN =
		ThreadLocal.withInitial(DirectByteBufDataInput::new);

	@Inject(method = "writeNbt(Lio/netty/buffer/ByteBuf;Lnet/minecraft/nbt/Tag;)V", at = @At("HEAD"), cancellable = true)
	private static void zircon$writeNbtDirect(ByteBuf buf, Tag tag, CallbackInfo ci) {
		if (tag == null) {
			tag = EndTag.INSTANCE;
		}
		DirectByteBufDataOutput out = ZIRCON_NBT_OUT.get();
		ByteBuf previous = out.swap(buf);
		try {
			NbtIo.writeAnyTag(tag, out);
		} catch (IOException e) {
			throw new EncoderException(e);
		} finally {
			out.reset(previous);
		}
		ci.cancel();
	}

	@Inject(method = "readNbt(Lio/netty/buffer/ByteBuf;Lnet/minecraft/nbt/NbtAccounter;)Lnet/minecraft/nbt/Tag;", at = @At("HEAD"), cancellable = true)
	private static void zircon$readNbtDirect(ByteBuf buf, NbtAccounter accounter, CallbackInfoReturnable<Tag> cir) {
		DirectByteBufDataInput in = ZIRCON_NBT_IN.get();
		ByteBuf previous = in.swap(buf);
		try {
			Tag tag = NbtIo.readAnyTag(in, accounter);
			cir.setReturnValue(tag.getId() == Tag.TAG_END ? null : tag);
		} catch (IOException e) {
			throw new EncoderException(e);
		} finally {
			in.reset(previous);
		}
	}
}
