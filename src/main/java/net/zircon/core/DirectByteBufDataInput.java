package net.zircon.core;

import io.netty.buffer.ByteBuf;

import java.io.DataInput;
import java.io.EOFException;
import java.io.IOException;
import java.io.UTFDataFormatException;
import java.nio.charset.StandardCharsets;

/**
 * Reusable {@link DataInput} reading directly from a Netty {@link ByteBuf}
 * without stream wrappers or per-string {@code byte[]}/{@code char[]} allocations on ASCII keys
 * and typical Modified UTF-8 strings.
 */
public final class DirectByteBufDataInput implements DataInput {
	private static final int MAX_UTF_SCRATCH_LENGTH = 1024;

	private ByteBuf buf;
	private char[] utfScratch;

	public ByteBuf swap(ByteBuf next) {
		ByteBuf previous = this.buf;
		this.buf = next;
		return previous;
	}

	public void reset(ByteBuf buf) {
		this.buf = buf;
	}

	private int requireReadable(int bytes) throws EOFException {
		int idx = buf.readerIndex();
		if (buf.writerIndex() - idx < bytes) {
			throw new EOFException();
		}
		return idx;
	}

	private char[] utfBuffer(int utflen) {
		if (utflen <= MAX_UTF_SCRATCH_LENGTH) {
			char[] scratch = this.utfScratch;
			if (scratch == null || scratch.length < utflen) {
				scratch = new char[Math.max(utflen, 64)];
				this.utfScratch = scratch;
			}
			return scratch;
		}
		return new char[utflen];
	}

	@Override
	public void readFully(byte[] b) throws IOException {
		readFully(b, 0, b.length);
	}

	@Override
	public void readFully(byte[] b, int off, int len) throws IOException {
		int idx = requireReadable(len);
		buf.getBytes(idx, b, off, len);
		buf.readerIndex(idx + len);
	}

	@Override
	public int skipBytes(int n) {
		if (n <= 0) {
			return 0;
		}
		int skipped = Math.min(buf.readableBytes(), n);
		buf.skipBytes(skipped);
		return skipped;
	}

	@Override
	public boolean readBoolean() throws IOException {
		int idx = requireReadable(1);
		boolean v = buf.getBoolean(idx);
		buf.readerIndex(idx + 1);
		return v;
	}

	@Override
	public byte readByte() throws IOException {
		int idx = requireReadable(1);
		byte v = buf.getByte(idx);
		buf.readerIndex(idx + 1);
		return v;
	}

	@Override
	public int readUnsignedByte() throws IOException {
		int idx = requireReadable(1);
		int v = buf.getUnsignedByte(idx);
		buf.readerIndex(idx + 1);
		return v;
	}

	@Override
	public short readShort() throws IOException {
		int idx = requireReadable(2);
		short v = buf.getShort(idx);
		buf.readerIndex(idx + 2);
		return v;
	}

	@Override
	public int readUnsignedShort() throws IOException {
		int idx = requireReadable(2);
		int v = buf.getUnsignedShort(idx);
		buf.readerIndex(idx + 2);
		return v;
	}

	@Override
	public char readChar() throws IOException {
		int idx = requireReadable(2);
		char v = buf.getChar(idx);
		buf.readerIndex(idx + 2);
		return v;
	}

	@Override
	public int readInt() throws IOException {
		int idx = requireReadable(4);
		int v = buf.getInt(idx);
		buf.readerIndex(idx + 4);
		return v;
	}

	@Override
	public long readLong() throws IOException {
		int idx = requireReadable(8);
		long v = buf.getLong(idx);
		buf.readerIndex(idx + 8);
		return v;
	}

	@Override
	public float readFloat() throws IOException {
		int idx = requireReadable(4);
		float v = buf.getFloat(idx);
		buf.readerIndex(idx + 4);
		return v;
	}

	@Override
	public double readDouble() throws IOException {
		int idx = requireReadable(8);
		double v = buf.getDouble(idx);
		buf.readerIndex(idx + 8);
		return v;
	}

	@Override
	public String readLine() throws IOException {
		if (buf.readableBytes() == 0) {
			return null;
		}
		StringBuilder sb = new StringBuilder();
		while (buf.isReadable()) {
			int c = buf.readUnsignedByte();
			if (c == '\n') {
				break;
			}
			if (c == '\r') {
				if (buf.isReadable() && buf.getUnsignedByte(buf.readerIndex()) == '\n') {
					buf.skipBytes(1);
				}
				break;
			}
			sb.append((char) c);
		}
		return sb.toString();
	}

	@Override
	public String readUTF() throws IOException {
		int utflen = readUnsignedShort();
		if (utflen == 0) {
			return "";
		}
		int start = requireReadable(utflen);
		int end = start + utflen;

		if (buf.hasArray()) {
			byte[] array = buf.array();
			int base = buf.arrayOffset() + start;
			int arrayEnd = base + utflen;
			boolean ascii = true;
			for (int i = base; i < arrayEnd; i++) {
				if (array[i] < 0) {
					ascii = false;
					break;
				}
			}
			if (ascii) {
				buf.readerIndex(end);
				return new String(array, base, utflen, StandardCharsets.US_ASCII);
			}
			return readModifiedUtf8Array(array, base, utflen, end);
		}

		boolean ascii;
		if (utflen >= 8) {
			int pos = start;
			ascii = true;
			while (pos + 8 <= end) {
				if ((buf.getLong(pos) & 0x8080808080808080L) != 0L) {
					ascii = false;
					break;
				}
				pos += 8;
			}
			if (ascii && pos < end) {
				long mask = (1L << ((end - pos) << 3)) - 1L;
				ascii = (buf.getLong(end - 8) & mask & 0x8080808080808080L) == 0L;
			}
		} else if (start + 8 <= buf.writerIndex()) {
			long mask = -1L << ((8 - utflen) << 3);
			ascii = (buf.getLong(start) & mask & 0x8080808080808080L) == 0L;
		} else {
			ascii = true;
			for (int i = start; i < end; i++) {
				if (buf.getByte(i) < 0) {
					ascii = false;
					break;
				}
			}
		}

		if (ascii) {
			String result = buf.toString(start, utflen, StandardCharsets.US_ASCII);
			buf.readerIndex(end);
			return result;
		}

		return readModifiedUtf8(start, utflen, end);
	}

	private String readModifiedUtf8Array(byte[] array, int base, int utflen, int endReaderIndex) throws UTFDataFormatException {
		char[] chars = utfBuffer(utflen);
		int charCount = 0;
		int pos = base;
		int end = base + utflen;

		while (pos < end) {
			int c = array[pos] & 0xFF;
			if (c < 128) {
				pos++;
				chars[charCount++] = (char) c;
			} else if ((c >> 5) == 0b110) {
				if (pos + 1 >= end) {
					throw new UTFDataFormatException("malformed input: partial character at end");
				}
				int c2 = array[pos + 1] & 0xFF;
				if ((c2 & 0xC0) != 0x80) {
					throw new UTFDataFormatException("malformed input around byte " + (pos - base + 1));
				}
				pos += 2;
				chars[charCount++] = (char) (((c & 0x1F) << 6) | (c2 & 0x3F));
			} else if ((c >> 4) == 0b1110) {
				if (pos + 2 >= end) {
					throw new UTFDataFormatException("malformed input: partial character at end");
				}
				int c2 = array[pos + 1] & 0xFF;
				int c3 = array[pos + 2] & 0xFF;
				if ((c2 & 0xC0) != 0x80 || (c3 & 0xC0) != 0x80) {
					throw new UTFDataFormatException("malformed input around byte " + (pos - base + 2));
				}
				pos += 3;
				chars[charCount++] = (char) (((c & 0x0F) << 12) | ((c2 & 0x3F) << 6) | (c3 & 0x3F));
			} else {
				throw new UTFDataFormatException("malformed input around byte " + (pos - base));
			}
		}

		buf.readerIndex(endReaderIndex);
		return new String(chars, 0, charCount);
	}

	private String readModifiedUtf8(int start, int utflen, int end) throws UTFDataFormatException {
		char[] chars = utfBuffer(utflen);
		int charCount = 0;
		int pos = start;

		while (pos < end) {
			int c = buf.getByte(pos) & 0xFF;
			if (c < 128) {
				pos++;
				chars[charCount++] = (char) c;
			} else if ((c >> 5) == 0b110) {
				if (pos + 1 >= end) {
					throw new UTFDataFormatException("malformed input: partial character at end");
				}
				int c2 = buf.getByte(pos + 1) & 0xFF;
				if ((c2 & 0xC0) != 0x80) {
					throw new UTFDataFormatException("malformed input around byte " + (pos - start + 1));
				}
				pos += 2;
				chars[charCount++] = (char) (((c & 0x1F) << 6) | (c2 & 0x3F));
			} else if ((c >> 4) == 0b1110) {
				if (pos + 2 >= end) {
					throw new UTFDataFormatException("malformed input: partial character at end");
				}
				int c2 = buf.getByte(pos + 1) & 0xFF;
				int c3 = buf.getByte(pos + 2) & 0xFF;
				if ((c2 & 0xC0) != 0x80 || (c3 & 0xC0) != 0x80) {
					throw new UTFDataFormatException("malformed input around byte " + (pos - start + 2));
				}
				pos += 3;
				chars[charCount++] = (char) (((c & 0x0F) << 12) | ((c2 & 0x3F) << 6) | (c3 & 0x3F));
			} else {
				throw new UTFDataFormatException("malformed input around byte " + (pos - start));
			}
		}

		buf.readerIndex(end);
		return new String(chars, 0, charCount);
	}
}
