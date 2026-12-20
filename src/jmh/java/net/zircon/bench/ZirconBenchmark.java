package net.zircon.bench;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufInputStream;
import io.netty.buffer.ByteBufOutputStream;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.zircon.core.DirectByteBufDataInput;
import net.zircon.core.DirectByteBufDataOutput;
import net.zircon.core.PacketByteBufCodecUtil;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.BitSet;
import java.util.concurrent.TimeUnit;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1, timeUnit = TimeUnit.SECONDS)
@Measurement(iterations = 5, time = 1, timeUnit = TimeUnit.SECONDS)
@Fork(3)
@State(Scope.Thread)
public class ZirconBenchmark {
	private static final String ASCII_UTF = "minecraft:chest";
	private static final String UNICODE_UTF = "café-日本語-🚀";

	private CompoundTag sampleNbt;
	private ByteBuf writeBuf;
	private ByteBuf readNbtBuf;
	private ByteBuf fixedReadBuf;
	private ByteBuf utfReadBufAscii;
	private ByteBuf utfReadBufUnicode;
	private FriendlyByteBuf vanillaWriteBuf;
	private FriendlyByteBuf vanillaFixedReadBuf;
	private BitSet dynamicBitSet;
	private BitSet fixedBitSet;
	private long[] sampleLongs;

	private DirectByteBufDataOutput directOut;
	private DirectByteBufDataInput directIn;

	@Setup(Level.Trial)
	public void setup() throws IOException {
		sampleNbt = new CompoundTag();
		sampleNbt.putString("id", "minecraft:chest");
		sampleNbt.putInt("x", 128);
		sampleNbt.putInt("y", 64);
		sampleNbt.putInt("z", -256);
		sampleNbt.putLongArray("MOTION_BLOCKING", new long[37]);
		ListTag items = new ListTag();
		for (int i = 0; i < 6; i++) {
			CompoundTag item = new CompoundTag();
			item.putByte("Slot", (byte) i);
			item.putString("id", "minecraft:diamond_pickaxe");
			item.putInt("count", 1);
			items.add(item);
		}
		sampleNbt.put("Items", items);

		writeBuf = Unpooled.buffer(8192);
		readNbtBuf = Unpooled.buffer(8192);
		FriendlyByteBuf.writeNbt(readNbtBuf, sampleNbt);

		fixedReadBuf = Unpooled.buffer(64);
		dynamicBitSet = new BitSet(128);
		dynamicBitSet.set(0);
		dynamicBitSet.set(17);
		dynamicBitSet.set(65);
		dynamicBitSet.set(120);
		fixedBitSet = new BitSet(24);
		fixedBitSet.set(1);
		fixedBitSet.set(9);
		fixedBitSet.set(21);
		FriendlyByteBuf.writeFixedBitSet(fixedReadBuf, fixedBitSet, 24);

		utfReadBufAscii = Unpooled.buffer(256);
		utfReadBufUnicode = Unpooled.buffer(256);
		DataOutputStream asciiOut = new DataOutputStream(new ByteBufOutputStream(utfReadBufAscii));
		asciiOut.writeUTF(ASCII_UTF);
		asciiOut.flush();
		DataOutputStream unicodeOut = new DataOutputStream(new ByteBufOutputStream(utfReadBufUnicode));
		unicodeOut.writeUTF(UNICODE_UTF);
		unicodeOut.flush();

		sampleLongs = new long[37];
		for (int i = 0; i < sampleLongs.length; i++) {
			sampleLongs[i] = i * 0x9E3779B97F4A7C15L;
		}

		vanillaWriteBuf = new FriendlyByteBuf(writeBuf);
		vanillaFixedReadBuf = new FriendlyByteBuf(fixedReadBuf);
		directOut = new DirectByteBufDataOutput();
		directIn = new DirectByteBufDataInput();
	}

	@TearDown(Level.Trial)
	public void tearDown() {
		writeBuf.release();
		readNbtBuf.release();
		fixedReadBuf.release();
		utfReadBufAscii.release();
		utfReadBufUnicode.release();
	}

	@Benchmark
	public int vanillaWriteNbt() {
		writeBuf.clear();
		FriendlyByteBuf.writeNbt(writeBuf, sampleNbt);
		return writeBuf.writerIndex();
	}

	@Benchmark
	public int zirconWriteNbt() {
		writeBuf.clear();
		directOut.reset(writeBuf);
		try {
			NbtIo.writeAnyTag(sampleNbt, directOut);
		} catch (IOException e) {
			throw new RuntimeException(e);
		} finally {
			directOut.reset(null);
		}
		return writeBuf.writerIndex();
	}

	@Benchmark
	public Tag vanillaReadNbt() {
		readNbtBuf.readerIndex(0);
		return FriendlyByteBuf.readNbt(readNbtBuf, NbtAccounter.unlimitedHeap());
	}

	@Benchmark
	public Tag zirconReadNbt() {
		readNbtBuf.readerIndex(0);
		directIn.reset(readNbtBuf);
		try {
			return NbtIo.readAnyTag(directIn, NbtAccounter.unlimitedHeap());
		} catch (IOException e) {
			throw new RuntimeException(e);
		} finally {
			directIn.reset(null);
		}
	}

	@Benchmark
	public void vanillaWriteUtfAscii() throws IOException {
		writeBuf.clear();
		DataOutputStream out = new DataOutputStream(new ByteBufOutputStream(writeBuf));
		out.writeUTF(ASCII_UTF);
		out.flush();
	}

	@Benchmark
	public void zirconWriteUtfAscii() {
		writeBuf.clear();
		directOut.reset(writeBuf);
		try {
			directOut.writeUTF(ASCII_UTF);
		} catch (IOException e) {
			throw new RuntimeException(e);
		} finally {
			directOut.reset(null);
		}
	}

	@Benchmark
	public void vanillaWriteUtfUnicode() throws IOException {
		writeBuf.clear();
		DataOutputStream out = new DataOutputStream(new ByteBufOutputStream(writeBuf));
		out.writeUTF(UNICODE_UTF);
		out.flush();
	}

	@Benchmark
	public void zirconWriteUtfUnicode() {
		writeBuf.clear();
		directOut.reset(writeBuf);
		try {
			directOut.writeUTF(UNICODE_UTF);
		} catch (IOException e) {
			throw new RuntimeException(e);
		} finally {
			directOut.reset(null);
		}
	}

	@Benchmark
	public String vanillaReadUtfAscii() throws IOException {
		utfReadBufAscii.readerIndex(0);
		DataInputStream in = new DataInputStream(new ByteBufInputStream(utfReadBufAscii));
		return in.readUTF();
	}

	@Benchmark
	public String zirconReadUtfAscii() throws IOException {
		utfReadBufAscii.readerIndex(0);
		directIn.reset(utfReadBufAscii);
		try {
			return directIn.readUTF();
		} finally {
			directIn.reset(null);
		}
	}

	@Benchmark
	public String vanillaReadUtfUnicode() throws IOException {
		utfReadBufUnicode.readerIndex(0);
		DataInputStream in = new DataInputStream(new ByteBufInputStream(utfReadBufUnicode));
		return in.readUTF();
	}

	@Benchmark
	public String zirconReadUtfUnicode() throws IOException {
		utfReadBufUnicode.readerIndex(0);
		directIn.reset(utfReadBufUnicode);
		try {
			return directIn.readUTF();
		} finally {
			directIn.reset(null);
		}
	}

	@Benchmark
	public int vanillaWriteBitSet() {
		writeBuf.clear();
		vanillaWriteBuf.writeBitSet(dynamicBitSet);
		return writeBuf.writerIndex();
	}

	@Benchmark
	public int zirconWriteBitSet() {
		writeBuf.clear();
		PacketByteBufCodecUtil.writeBitSet(writeBuf, dynamicBitSet);
		return writeBuf.writerIndex();
	}

	@Benchmark
	public int vanillaWriteFixedBitSet() {
		writeBuf.clear();
		FriendlyByteBuf.writeFixedBitSet(writeBuf, fixedBitSet, 24);
		return writeBuf.writerIndex();
	}

	@Benchmark
	public int zirconWriteFixedBitSet() {
		writeBuf.clear();
		PacketByteBufCodecUtil.writeFixedBitSet(writeBuf, fixedBitSet, 24);
		return writeBuf.writerIndex();
	}

	@Benchmark
	public BitSet vanillaReadFixedBitSet() {
		fixedReadBuf.readerIndex(0);
		return vanillaFixedReadBuf.readFixedBitSet(24);
	}

	@Benchmark
	public BitSet zirconReadFixedBitSet() {
		fixedReadBuf.readerIndex(0);
		return PacketByteBufCodecUtil.readSmallFixedBitSet(fixedReadBuf, 24);
	}

	@Benchmark
	public int vanillaWriteLongArray() {
		writeBuf.clear();
		vanillaWriteBuf.writeLongArray(sampleLongs);
		return writeBuf.writerIndex();
	}

	@Benchmark
	public int zirconWriteLongArray() {
		writeBuf.clear();
		PacketByteBufCodecUtil.writeLongArray(writeBuf, sampleLongs);
		return writeBuf.writerIndex();
	}

	@Benchmark
	public int vanillaWriteFixedSizeLongArray() {
		writeBuf.clear();
		FriendlyByteBuf.writeFixedSizeLongArray(writeBuf, sampleLongs);
		return writeBuf.writerIndex();
	}

	@Benchmark
	public int zirconWriteFixedSizeLongArray() {
		writeBuf.clear();
		PacketByteBufCodecUtil.writeFixedSizeLongArray(writeBuf, sampleLongs);
		return writeBuf.writerIndex();
	}
}
