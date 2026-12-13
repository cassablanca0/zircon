package net.zircon.test;

import io.netty.buffer.Unpooled;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.spongepowered.asm.mixin.MixinEnvironment;

import java.util.BitSet;

import static org.junit.jupiter.api.Assertions.*;

final class PacketByteBufMixinTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void mixinEnvironmentAuditsCleanlyAndZirconIsLoaded() {
		assertTrue(FabricLoader.getInstance().isModLoaded("zircon"));
		MixinEnvironment.getCurrentEnvironment().audit();
	}

	@Test
	void nbtRoundTripThroughFriendlyByteBuf() {
		CompoundTag root = new CompoundTag();
		root.putString("ascii_key", "minecraft:overworld");
		root.putString("unicode_key", "café-日本語-\uD83D\uDE80");
		root.putInt("int_val", 123456);
		root.putLongArray("heightmap", new long[]{1L, -1L, 0x0123456789ABCDEFL});

		CompoundTag nested = new CompoundTag();
		nested.putBoolean("flag", true);
		ListTag list = new ListTag();
		list.add(StringTag.valueOf("entry-1"));
		list.add(StringTag.valueOf("entry-\0-null"));
		nested.put("items", list);
		root.put("nested", nested);

		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
		try {
			buf.writeNbt(root);
			buf.writeNbt((Tag) null);

			CompoundTag readRoot = buf.readNbt();
			Tag readNull = buf.readNbt(NbtAccounter.unlimitedHeap());

			assertEquals(root, readRoot);
			assertNull(readNull);
			assertEquals(0, buf.readableBytes());
		} finally {
			buf.release();
		}
	}

	@Test
	void bitSetAndLongArrayRoundTripThroughFriendlyByteBuf() {
		BitSet dynamic = new BitSet();
		dynamic.set(0);
		dynamic.set(65);
		dynamic.set(129);

		BitSet fixed = new BitSet();
		fixed.set(3);
		fixed.set(18);
		fixed.set(22);

		long[] longs = {10L, 20L, -30L};

		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
		try {
			buf.writeBitSet(dynamic);
			buf.writeFixedBitSet(fixed, 24);
			buf.writeLongArray(longs);

			assertEquals(dynamic, buf.readBitSet());
			assertEquals(fixed, buf.readFixedBitSet(24));
			assertArrayEquals(longs, buf.readLongArray());
			assertEquals(0, buf.readableBytes());
		} finally {
			buf.release();
		}
	}
}
