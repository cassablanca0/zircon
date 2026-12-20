package net.zircon.core;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;

import java.io.DataOutput;
import java.io.IOException;
import java.io.UTFDataFormatException;

/**
 * Reusable {@link DataOutput} writing directly to a Netty {@link ByteBuf}
 * without stream wrappers or {@code DataOutputStream.writeUTF} buffer allocations.
 */
public final class DirectByteBufDataOutput implements DataOutput {
	private static final int MAX_UTF_BYTES = 65535;
	private static final int ASCII_ARRAY_COPY_THRESHOLD = 32;

	private ByteBuf buf;

	public ByteBuf swap(ByteBuf next) {
		ByteBuf previous = this.buf;
		this.buf = next;
		return previous;
	}

	public void reset(ByteBuf buf) {
		this.buf = buf;
	}

	@Override
	public void write(int b) {
		buf.writeByte(b);
	}

	@Override
	public void write(byte[] b) {
		buf.writeBytes(b);
	}

	@Override
	public void write(byte[] b, int off, int len) {
		buf.writeBytes(b, off, len);
	}

	@Override
	public void writeBoolean(boolean v) {
		buf.writeBoolean(v);
	}

	@Override
	public void writeByte(int v) {
		buf.writeByte(v);
	}

	@Override
	public void writeShort(int v) {
		buf.writeShort(v);
	}

	@Override
	public void writeChar(int v) {
		buf.writeChar(v);
	}

	@Override
	public void writeInt(int v) {
		buf.writeInt(v);
	}

	@Override
	public void writeLong(long v) {
		buf.writeLong(v);
	}

	@Override
	public void writeFloat(float v) {
		buf.writeFloat(v);
	}

	@Override
	public void writeDouble(double v) {
		buf.writeDouble(v);
	}

	@Override
	public void writeBytes(String s) {
		int len = s.length();
		if (len == 0) {
			return;
		}
		buf.ensureWritable(len);
		int idx = buf.writerIndex();
		if (buf.hasArray()) {
			byte[] array = buf.array();
			int pos = buf.arrayOffset() + idx;
			for (int i = 0; i < len; i++) {
				array[pos + i] = (byte) s.charAt(i);
			}
		} else {
			for (int i = 0; i < len; i++) {
				buf.setByte(idx + i, s.charAt(i));
			}
		}
		buf.writerIndex(idx + len);
	}

	@Override
	public void writeChars(String s) {
		int len = s.length();
		if (len == 0) {
			return;
		}
		int byteLen = len << 1;
		buf.ensureWritable(byteLen);
		int idx = buf.writerIndex();
		for (int i = 0; i < len; i++) {
			buf.setChar(idx, s.charAt(i));
			idx += 2;
		}
		buf.writerIndex(idx);
	}

	@Override
	public void writeUTF(String s) throws IOException {
		int strlen = s.length();
		if (strlen == 0) {
			buf.writeShort(0);
			return;
		}
		// Every char encodes to at least 1 byte in Modified UTF-8.
		if (strlen > MAX_UTF_BYTES) {
			throw new UTFDataFormatException("encoded string too long: >= " + strlen + " bytes");
		}

		int utflen = 0;
		boolean ascii = true;
		for (int i = 0; i < strlen; i++) {
			char c = s.charAt(i);
			if (c >= 0x0001 && c <= 0x007F) {
				utflen++;
			} else {
				ascii = false;
				utflen += (c > 0x07FF) ? 3 : 2;
			}
		}

		if (utflen > MAX_UTF_BYTES) {
			throw new UTFDataFormatException("encoded string too long: " + utflen + " bytes");
		}

		buf.ensureWritable(utflen + 2);
		int idx = buf.writerIndex();
		buf.setShort(idx, utflen);
		idx += 2;

		if (ascii) {
			if (buf.hasArray() && strlen <= ASCII_ARRAY_COPY_THRESHOLD) {
				byte[] array = buf.array();
				int pos = buf.arrayOffset() + idx;
				for (int i = 0; i < strlen; i++) {
					array[pos + i] = (byte) s.charAt(i);
				}
				buf.writerIndex(idx + strlen);
			} else {
				buf.writerIndex(idx);
				ByteBufUtil.writeAscii(buf, s);
			}
			return;
		}

		if (buf.hasArray()) {
			byte[] array = buf.array();
			int pos = buf.arrayOffset() + idx;
			for (int i = 0; i < strlen; i++) {
				char c = s.charAt(i);
				if (c >= 0x0001 && c <= 0x007F) {
					array[pos++] = (byte) c;
				} else if (c > 0x07FF) {
					array[pos++] = (byte) (0xE0 | ((c >> 12) & 0x0F));
					array[pos++] = (byte) (0x80 | ((c >> 6) & 0x3F));
					array[pos++] = (byte) (0x80 | (c & 0x3F));
				} else {
					array[pos++] = (byte) (0xC0 | ((c >> 6) & 0x1F));
					array[pos++] = (byte) (0x80 | (c & 0x3F));
				}
			}
		} else {
			int pos = idx;
			for (int i = 0; i < strlen; i++) {
				char c = s.charAt(i);
				if (c >= 0x0001 && c <= 0x007F) {
					buf.setByte(pos++, c);
				} else if (c > 0x07FF) {
					buf.setByte(pos++, 0xE0 | ((c >> 12) & 0x0F));
					buf.setByte(pos++, 0x80 | ((c >> 6) & 0x3F));
					buf.setByte(pos++, 0x80 | (c & 0x3F));
				} else {
					buf.setByte(pos++, 0xC0 | ((c >> 6) & 0x1F));
					buf.setByte(pos++, 0x80 | (c & 0x3F));
				}
			}
		}
		buf.writerIndex(idx + utflen);
	}
}
