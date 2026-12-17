package net.zircon.core;

import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.EncoderException;

import java.util.BitSet;

/**
 * Allocation-free packet buffer helpers for {@link BitSet} and {@code long[]} serialization.
 */
public final class PacketByteBufCodecUtil {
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
			long word = firstWord(bitSet);
			switch (byteCount) {
				case 1 -> buf.writeByte((int) word);
				case 2 -> buf.writeShortLE((int) word);
				case 3 -> buf.writeMediumLE((int) word);
				case 4 -> buf.writeIntLE((int) word);
				case 5 -> {
					buf.writeIntLE((int) word);
					buf.writeByte((int) (word >>> 32));
				}
				case 6 -> {
					buf.writeIntLE((int) word);
					buf.writeShortLE((int) (word >>> 32));
				}
				case 7 -> {
					buf.writeIntLE((int) word);
					buf.writeMediumLE((int) (word >>> 32));
				}
				case 8 -> buf.writeLongLE(word);
				default -> throw new AssertionError(byteCount);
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

	private static long firstWord(BitSet bitSet) {
		long word = 0L;
		for (int bit = bitSet.nextSetBit(0); bit >= 0; bit = bitSet.nextSetBit(bit + 1)) {
			word |= 1L << bit;
		}
		return word;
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
