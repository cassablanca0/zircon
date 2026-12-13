package net.zircon.core;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.handler.codec.EncoderException;

/**
 * Encodes UTF-8 packet strings directly into the target {@link ByteBuf}
 * without allocating or copying through an intermediate buffer.
 */
public final class PacketStringEncoder {
	private static final int MAX_ONE_BYTE_VARINT_CHARS = 42;
	private static final int MAX_SAFE_UTF8_CHAR_LIMIT = Integer.MAX_VALUE / 3;

	private PacketStringEncoder() {
	}

	public static void encode(ByteBuf buf, CharSequence value, int maxLength) {
		int charLength = value.length();
		if (charLength > maxLength) {
			throw new EncoderException("String too big (was " + charLength + " characters, max " + maxLength + ")");
		}
		if (charLength == 0) {
			buf.writeByte(0);
			return;
		}
		if (charLength <= MAX_ONE_BYTE_VARINT_CHARS && maxLength <= MAX_SAFE_UTF8_CHAR_LIMIT) {
			int lengthIndex = buf.writerIndex();
			buf.writeByte(0);
			int byteLength = ByteBufUtil.writeUtf8(buf, value);
			buf.setByte(lengthIndex, byteLength);
			return;
		}

		int byteLength = ByteBufUtil.utf8Bytes(value);
		int maxByteLength = ByteBufUtil.utf8MaxBytes(maxLength);
		if (byteLength > maxByteLength) {
			throw new EncoderException("String too big (was " + byteLength + " bytes encoded, max " + maxByteLength + ")");
		}

		writeVarInt(buf, byteLength);
		ByteBufUtil.reserveAndWriteUtf8(buf, value, byteLength);
	}

	private static void writeVarInt(ByteBuf buf, int value) {
		while ((value & ~0x7F) != 0) {
			buf.writeByte((value & 0x7F) | 0x80);
			value >>>= 7;
		}
		buf.writeByte(value);
	}
}
