package net.zircon.core;

import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.EncoderException;
import sun.misc.Unsafe;

import java.lang.reflect.Field;
import java.util.BitSet;

/**
 * Allocation-free packet buffer helpers for {@link BitSet} and {@code long[]} serialization.
 */
public final class PacketByteBufCodecUtil {
	private static final Unsafe UNSAFE;
	private static final long BITSET_WORDS_OFFSET;

	static {
		Unsafe unsafe = null;
		long offset = -1;
		try {
			Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
			theUnsafe.setAccessible(true);
			unsafe = (Unsafe) theUnsafe.get(null);
			offset = unsafe.objectFieldOffset(BitSet.class.getDeclaredField("words"));
		} catch (Throwable ignored) {
		}
		UNSAFE = unsafe;
		BITSET_WORDS_OFFSET = offset;
	}

	private PacketByteBufCodecUtil() {
	}

	public static void writeBitSet(ByteBuf buf, BitSet bitSet) {
		int bitLength = bitSet.length();
		if (bitLength == 0) {
			writeVarInt(buf, 0);
			return;
		}

		int wordCount = (bitLength + 63) >>> 6;
		writeVarInt(buf, wordCount);
		buf.ensureWritable(wordCount << 3);

		if (UNSAFE != null) {
			long[] words = (long[]) UNSAFE.getObject(bitSet, BITSET_WORDS_OFFSET);
			if (words != null && words.length >= wordCount) {
				for (int i = 0; i < wordCount; i++) {
					buf.writeLong(words[i]);
				}
				return;
			}
		}

		int currentWord = 0;
		long word = 0L;
		for (int bit = bitSet.nextSetBit(0); bit >= 0; bit = bitSet.nextSetBit(bit + 1)) {
			int wordIndex = bit >>> 6;
			while (currentWord < wordIndex) {
				buf.writeLong(word);
				word = 0L;
				currentWord++;
			}
			word |= 1L << bit;
		}
		buf.writeLong(word);
	}

	public static void writeFixedBitSet(ByteBuf buf, BitSet bitSet, int size) {
		if (bitSet.length() > size) {
			throw new EncoderException("BitSet is larger than expected size (" + bitSet.length() + ">" + size + ")");
		}
		int byteCount = (size + 7) >>> 3;
		if (byteCount == 0) {
			return;
		}
		buf.ensureWritable(byteCount);

		if (byteCount <= 8) {
			long word = 0L;
			for (int bit = bitSet.nextSetBit(0); bit >= 0; bit = bitSet.nextSetBit(bit + 1)) {
				word |= 1L << bit;
			}
			for (int i = 0; i < byteCount; i++) {
				buf.writeByte((int) word);
				word >>>= 8;
			}
			return;
		}

		for (int byteIdx = 0; byteIdx < byteCount; byteIdx++) {
			int baseBit = byteIdx << 3;
			int b = 0;
			for (int i = 0; i < 8; i++) {
				if (bitSet.get(baseBit + i)) {
					b |= (1 << i);
				}
			}
			buf.writeByte(b);
		}
	}

	public static BitSet readSmallFixedBitSet(ByteBuf buf, int size) {
		int byteCount = (size + 7) >>> 3;
		long word = 0L;
		for (int i = 0; i < byteCount; i++) {
			word |= ((long) buf.readUnsignedByte()) << (i << 3);
		}
		if (word == 0L) {
			return new BitSet(0);
		}
		BitSet bitSet = new BitSet(64 - Long.numberOfLeadingZeros(word));
		while (word != 0L) {
			int bit = Long.numberOfTrailingZeros(word);
			bitSet.set(bit);
			word &= word - 1L;
		}
		return bitSet;
	}

	public static void writeLongArray(ByteBuf buf, long[] array) {
		writeVarInt(buf, array.length);
		buf.ensureWritable(array.length << 3);
		for (long value : array) {
			buf.writeLong(value);
		}
	}

	public static void writeFixedSizeLongArray(ByteBuf buf, long[] array) {
		buf.ensureWritable(array.length << 3);
		for (long value : array) {
			buf.writeLong(value);
		}
	}

	private static void writeVarInt(ByteBuf buf, int value) {
		while ((value & ~0x7F) != 0) {
			buf.writeByte((value & 0x7F) | 0x80);
			value >>>= 7;
		}
		buf.writeByte(value);
	}
}
