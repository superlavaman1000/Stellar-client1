package com.stellarclient.music.mp3;

import static com.stellarclient.music.mp3.Mp3Tables.*;

import java.util.Arrays;

/**
 * An MPEG audio Layer III (".mp3") decoder in plain Java: MPEG-1, MPEG-2 and MPEG-2.5, mono and stereo,
 * every bitrate including variable and free-format streams. Layers I and II are not decoded.
 *
 * <p>This is a line-for-line Java port of the scalar code path of minimp3
 * (https://github.com/lieff/minimp3), which its authors dedicated to the public domain under CC0 1.0.
 * Function and variable names follow the original so the two can be compared side by side.
 *
 * <p>Use: feed {@link #decodeFrame} a window of the file; it finds the next frame, decodes it into 16-bit
 * interleaved samples and reports how many bytes it used in {@link FrameInfo#frameBytes}.
 */
public final class Mp3Decoder {
	/** Most samples one frame can hold (1152 per channel, two channels). */
	public static final int MAX_SAMPLES_PER_FRAME = 1152 * 2;

	private static final int MAX_FREE_FORMAT_FRAME_SIZE = 2304;
	private static final int MAX_FRAME_SYNC_MATCHES = 10;
	private static final int MAX_L3_FRAME_PAYLOAD_BYTES = MAX_FREE_FORMAT_FRAME_SIZE;
	private static final int MAX_BITRESERVOIR_BYTES = 511;
	private static final int SHORT_BLOCK_TYPE = 2;
	private static final int STOP_BLOCK_TYPE = 3;
	private static final int HDR_SIZE = 4;
	private static final int BITS_DEQUANTIZER_OUT = -1;
	private static final int MAX_SCF = 255 + BITS_DEQUANTIZER_OUT * 4 - 210;
	private static final int MAX_SCFI = (MAX_SCF + 3) & ~3;

	/** What {@link #decodeFrame} found. */
	public static final class FrameInfo {
		/** Bytes to move forward in the input: the frame plus any junk in front of it. */
		public int frameBytes;
		/** Where the frame started inside the window given to {@link #decodeFrame}. */
		public int frameOffset;
		public int channels;
		public int hz;
		public int layer;
		public int bitrateKbps;
	}

	private static final class GrInfo {
		int[] sfbtab;
		int part23Length;
		int bigValues;
		int scalefacCompress;
		int globalGain;
		int blockType;
		int mixedBlockFlag;
		int nLongSfb;
		int nShortSfb;
		final int[] tableSelect = new int[3];
		final int[] regionCount = new int[3];
		final int[] subblockGain = new int[3];
		int preflag;
		int scalefacScale;
		int count1Table;
		int scfsi;
	}

	/** A big-endian bit reader over part of a byte array. */
	private static final class Bits {
		byte[] buf;
		int base;
		int pos;
		int limit;

		void init(byte[] data, int base, int bytes) {
			this.buf = data;
			this.base = base;
			this.pos = 0;
			this.limit = bytes * 8;
		}

		int get(int n) {
			int s = pos & 7;
			int shl = n + s;
			int p = base + (pos >> 3);
			if ((pos += n) > limit) return 0;
			int cache = 0;
			int next = (buf[p++] & 0xFF) & (255 >> s);
			while ((shl -= 8) > 0) {
				cache |= next << shl;
				next = buf[p++] & 0xFF;
			}
			return cache | (next >>> -shl);
		}
	}

	// ---- decoder state kept between frames (mp3dec_t)
	private final float[] mdctOverlap = new float[2 * 9 * 32];
	private final float[] qmfState = new float[15 * 2 * 32];
	private int reserv;
	private int freeFormatBytes;
	private final byte[] header = new byte[4];
	private final byte[] reservBuf = new byte[MAX_BITRESERVOIR_BYTES];

	// ---- scratch space reused for every frame (mp3dec_scratch_t)
	private final Bits bs = new Bits();
	private final Bits bsFrame = new Bits();
	private final byte[] maindata = new byte[MAX_BITRESERVOIR_BYTES + MAX_L3_FRAME_PAYLOAD_BYTES + 8];
	private final GrInfo[] grInfo = {new GrInfo(), new GrInfo(), new GrInfo(), new GrInfo()};
	private final float[] grbuf = new float[2 * 576];
	private final float[] scf = new float[40];
	private final float[] syn = new float[(18 + 15) * 2 * 32];
	private final int[][] istPos = new int[2][39 + 4];
	private final int[] iscf = new int[40 + 4];
	private final int[] scfSize = new int[4];
	private final int[] maxBand = new int[3];
	private final float[] co = new float[9];
	private final float[] si = new float[9];
	private final float[] tmp18 = new float[18];
	private final float[] dctT = new float[32];

	/** Forgets everything decoded so far (after a jump in the file). */
	public void reset() {
		Arrays.fill(mdctOverlap, 0);
		Arrays.fill(qmfState, 0);
		reserv = 0;
		freeFormatBytes = 0;
		Arrays.fill(header, (byte) 0);
	}

	// ------------------------------------------------------------------ frame headers

	private static int b(byte[] h, int o) {
		return h[o] & 0xFF;
	}

	private static boolean isMono(byte[] h, int o) {
		return (b(h, o + 3) & 0xC0) == 0xC0;
	}

	private static boolean isMsStereo(byte[] h, int o) {
		return (b(h, o + 3) & 0xE0) == 0x60;
	}

	private static boolean isFreeFormat(byte[] h, int o) {
		return (b(h, o + 2) & 0xF0) == 0;
	}

	private static boolean isCrc(byte[] h, int o) {
		return (b(h, o + 1) & 1) == 0;
	}

	private static boolean testMpeg1(byte[] h, int o) {
		return (b(h, o + 1) & 0x8) != 0;
	}

	private static boolean testNotMpeg25(byte[] h, int o) {
		return (b(h, o + 1) & 0x10) != 0;
	}

	private static boolean testIStereo(byte[] h, int o) {
		return (b(h, o + 3) & 0x10) != 0;
	}

	private static boolean testMsStereo(byte[] h, int o) {
		return (b(h, o + 3) & 0x20) != 0;
	}

	private static int getLayer(byte[] h, int o) {
		return (b(h, o + 1) >> 1) & 3;
	}

	private static int getBitrate(byte[] h, int o) {
		return b(h, o + 2) >> 4;
	}

	private static int getSampleRate(byte[] h, int o) {
		return (b(h, o + 2) >> 2) & 3;
	}

	private static int getMySampleRate(byte[] h, int o) {
		return getSampleRate(h, o) + (((b(h, o + 1) >> 3) & 1) + ((b(h, o + 1) >> 4) & 1)) * 3;
	}

	private static boolean isFrame576(byte[] h, int o) {
		return (b(h, o + 1) & 14) == 2;
	}

	private static boolean isLayer1(byte[] h, int o) {
		return (b(h, o + 1) & 6) == 6;
	}

	/** True when four bytes look like a frame header. */
	public static boolean hdrValid(byte[] h, int o) {
		return b(h, o) == 0xff
			&& ((b(h, o + 1) & 0xF0) == 0xf0 || (b(h, o + 1) & 0xFE) == 0xe2)
			&& getLayer(h, o) != 0
			&& getBitrate(h, o) != 15
			&& getSampleRate(h, o) != 3;
	}

	private static boolean hdrCompare(byte[] h1, int o1, byte[] h2, int o2) {
		return hdrValid(h2, o2)
			&& ((b(h1, o1 + 1) ^ b(h2, o2 + 1)) & 0xFE) == 0
			&& ((b(h1, o1 + 2) ^ b(h2, o2 + 2)) & 0x0C) == 0
			&& isFreeFormat(h1, o1) == isFreeFormat(h2, o2);
	}

	public static int hdrBitrateKbps(byte[] h, int o) {
		return 2 * HALFRATE[testMpeg1(h, o) ? 1 : 0][getLayer(h, o) - 1][getBitrate(h, o)];
	}

	public static int hdrSampleRateHz(byte[] h, int o) {
		int hz = getSampleRate(h, o) == 0 ? 44100 : getSampleRate(h, o) == 1 ? 48000 : 32000;
		return hz >> (testMpeg1(h, o) ? 0 : 1) >> (testNotMpeg25(h, o) ? 0 : 1);
	}

	/** Samples per channel in one frame. */
	public static int hdrFrameSamples(byte[] h, int o) {
		return isLayer1(h, o) ? 384 : (1152 >> (isFrame576(h, o) ? 1 : 0));
	}

	/** Frame length in bytes without the padding byte; {@code freeFormatSize} for free-format frames. */
	public static int hdrFrameBytes(byte[] h, int o, int freeFormatSize) {
		int frameBytes = hdrFrameSamples(h, o) * hdrBitrateKbps(h, o) * 125 / hdrSampleRateHz(h, o);
		if (isLayer1(h, o)) frameBytes &= ~3;
		return frameBytes != 0 ? frameBytes : freeFormatSize;
	}

	public static int hdrPadding(byte[] h, int o) {
		return (b(h, o + 2) & 0x2) != 0 ? (isLayer1(h, o) ? 4 : 1) : 0;
	}

	/** 3 for Layer III (the only layer this decoder plays), 2 or 1 otherwise. */
	public static int hdrLayer(byte[] h, int o) {
		return 4 - getLayer(h, o);
	}

	public static int hdrChannels(byte[] h, int o) {
		return isMono(h, o) ? 1 : 2;
	}

	/** Bytes of side information after the header (and CRC) of a Layer III frame. */
	public static int hdrSideInfoBytes(byte[] h, int o) {
		boolean mono = isMono(h, o);
		return testMpeg1(h, o) ? (mono ? 17 : 32) : (mono ? 9 : 17);
	}

	public static boolean hdrHasCrc(byte[] h, int o) {
		return isCrc(h, o);
	}

	// ------------------------------------------------------------------ Layer III

	private int readSideInfo(Bits bs, byte[] hdr, int ho) {
		int tables;
		int scfsi = 0;
		int mainDataBegin;
		int part23Sum = 0;
		boolean mono = isMono(hdr, ho);
		boolean mpeg1 = testMpeg1(hdr, ho);
		int grCount = mono ? 1 : 2;
		int srIdx = getMySampleRate(hdr, ho);
		srIdx -= (srIdx != 0) ? 1 : 0;

		if (mpeg1) {
			grCount *= 2;
			mainDataBegin = bs.get(9);
			scfsi = bs.get(7 + grCount);
		} else {
			mainDataBegin = bs.get(8 + grCount) >> grCount;
		}

		int g = 0;
		do {
			GrInfo gr = grInfo[g++];
			if (mono) scfsi <<= 4;
			gr.part23Length = bs.get(12);
			part23Sum += gr.part23Length;
			gr.bigValues = bs.get(9);
			if (gr.bigValues > 288) return -1;
			gr.globalGain = bs.get(8);
			gr.scalefacCompress = bs.get(mpeg1 ? 4 : 9);
			gr.sfbtab = SCF_LONG[srIdx];
			gr.nLongSfb = 22;
			gr.nShortSfb = 0;
			if (bs.get(1) != 0) {
				gr.blockType = bs.get(2);
				if (gr.blockType == 0) return -1;
				gr.mixedBlockFlag = bs.get(1);
				gr.regionCount[0] = 7;
				gr.regionCount[1] = 255;
				if (gr.blockType == SHORT_BLOCK_TYPE) {
					scfsi &= 0x0F0F;
					if (gr.mixedBlockFlag == 0) {
						gr.regionCount[0] = 8;
						gr.sfbtab = SCF_SHORT[srIdx];
						gr.nLongSfb = 0;
						gr.nShortSfb = 39;
					} else {
						gr.sfbtab = SCF_MIXED[srIdx];
						gr.nLongSfb = mpeg1 ? 8 : 6;
						gr.nShortSfb = 30;
					}
				}
				tables = bs.get(10);
				tables <<= 5;
				gr.subblockGain[0] = bs.get(3);
				gr.subblockGain[1] = bs.get(3);
				gr.subblockGain[2] = bs.get(3);
			} else {
				gr.blockType = 0;
				gr.mixedBlockFlag = 0;
				tables = bs.get(15);
				gr.regionCount[0] = bs.get(4);
				gr.regionCount[1] = bs.get(3);
				gr.regionCount[2] = 255;
			}
			gr.tableSelect[0] = tables >> 10;
			gr.tableSelect[1] = (tables >> 5) & 31;
			gr.tableSelect[2] = tables & 31;
			gr.preflag = mpeg1 ? bs.get(1) : (gr.scalefacCompress >= 500 ? 1 : 0);
			gr.scalefacScale = bs.get(1);
			gr.count1Table = bs.get(1);
			gr.scfsi = (scfsi >> 12) & 15;
			scfsi <<= 4;
		} while (--grCount != 0);

		if (part23Sum + bs.pos > bs.limit + mainDataBegin * 8) return -1;
		return mainDataBegin;
	}

	private void readScalefactors(int[] scf, int[] istPos, int[] scfSize, int[] scfCount, int countOff, Bits bitbuf, int scfsi) {
		int o = 0;
		for (int i = 0; i < 4 && scfCount[countOff + i] != 0; i++, scfsi *= 2) {
			int cnt = scfCount[countOff + i];
			if ((scfsi & 8) != 0) {
				System.arraycopy(istPos, o, scf, o, cnt);
			} else {
				int bits = scfSize[i];
				if (bits == 0) {
					Arrays.fill(scf, o, o + cnt, 0);
					Arrays.fill(istPos, o, o + cnt, 0);
				} else {
					int maxScf = (scfsi < 0) ? (1 << bits) - 1 : -1;
					for (int k = 0; k < cnt; k++) {
						int s = bitbuf.get(bits);
						istPos[o + k] = (s == maxScf ? 255 : s);
						scf[o + k] = s;
					}
				}
			}
			o += cnt;
		}
		scf[o] = scf[o + 1] = scf[o + 2] = 0;
	}

	private static float ldexpQ2(float y, int expQ2) {
		int e;
		do {
			e = Math.min(30 * 4, expQ2);
			y *= EXPFRAC[e & 3] * (float) ((1 << 30) >> (e >> 2));
		} while ((expQ2 -= e) > 0);
		return y;
	}

	private void decodeScalefactors(byte[] hdr, int ho, int[] istPos, Bits bs, GrInfo gr, float[] scf, int ch) {
		int[] scfPartition = SCF_PARTITIONS[(gr.nShortSfb != 0 ? 1 : 0) + (gr.nLongSfb == 0 ? 1 : 0)];
		int partOff = 0;
		int scfShift = gr.scalefacScale + 1;
		int scfsi = gr.scfsi;

		if (testMpeg1(hdr, ho)) {
			int part = SCFC_DECODE[gr.scalefacCompress];
			scfSize[1] = scfSize[0] = part >> 2;
			scfSize[3] = scfSize[2] = part & 3;
		} else {
			int ist = testIStereo(hdr, ho) && ch != 0 ? 1 : 0;
			int sfc = gr.scalefacCompress >> ist;
			int k;
			int modprod;
			for (k = ist * 3 * 4; sfc >= 0; sfc -= modprod, k += 4) {
				modprod = 1;
				for (int i = 3; i >= 0; i--) {
					scfSize[i] = sfc / modprod % MOD[k + i];
					modprod *= MOD[k + i];
				}
			}
			partOff = k;
			scfsi = -16;
		}
		readScalefactors(iscf, istPos, scfSize, scfPartition, partOff, bs, scfsi);

		if (gr.nShortSfb != 0) {
			int sh = 3 - scfShift;
			for (int i = 0; i < gr.nShortSfb; i += 3) {
				iscf[gr.nLongSfb + i] = (iscf[gr.nLongSfb + i] + (gr.subblockGain[0] << sh)) & 0xFF;
				iscf[gr.nLongSfb + i + 1] = (iscf[gr.nLongSfb + i + 1] + (gr.subblockGain[1] << sh)) & 0xFF;
				iscf[gr.nLongSfb + i + 2] = (iscf[gr.nLongSfb + i + 2] + (gr.subblockGain[2] << sh)) & 0xFF;
			}
		} else if (gr.preflag != 0) {
			for (int i = 0; i < 10; i++) iscf[11 + i] = (iscf[11 + i] + PREAMP[i]) & 0xFF;
		}

		int gainExp = gr.globalGain + BITS_DEQUANTIZER_OUT * 4 - 210 - (isMsStereo(hdr, ho) ? 2 : 0);
		float gain = ldexpQ2(1 << (MAX_SCFI / 4), MAX_SCFI - gainExp);
		for (int i = 0; i < gr.nLongSfb + gr.nShortSfb; i++) {
			scf[i] = ldexpQ2(gain, iscf[i] << scfShift);
		}
	}

	private static float pow43(int x) {
		if (x < 129) return POW43[16 + x];
		int mult = 256;
		if (x < 1024) {
			mult = 16;
			x <<= 3;
		}
		int sign = 2 * x & 64;
		float frac = (float) ((x & 63) - sign) / ((x & ~63) + sign);
		return POW43[16 + ((x + sign) >> 6)] * (1.f + frac * ((4.f / 3) + frac * (2.f / 9))) * mult;
	}

	/** Huffman-decodes and dequantizes one channel of one granule into {@code dst[d..d+576)}. */
	private void huffman(float[] dst, int d, Bits bs, GrInfo gr, float[] scf, int layer3grLimit) {
		float one = 0.0f;
		int ireg = 0;
		int bigValCnt = gr.bigValues;
		int[] sfb = gr.sfbtab;
		int sfbI = 0;
		int scfI = 0;
		byte[] buf = bs.buf;
		int bufBase = bs.base;
		int next = bufBase + bs.pos / 8;
		int end = bufBase + bs.limit / 8;
		int cache = 0;
		int pairsToDecode;
		int np;
		int sh = (bs.pos & 7) - 8;
		for (int prefill = 0; prefill < 4; prefill++) {
			cache = (cache << 8) | (next + prefill < end ? buf[next + prefill] & 0xFF : 0);
		}
		cache <<= (bs.pos & 7);
		next += 4;

		while (bigValCnt > 0 && ((next - bufBase) * 8 - 24 + sh) <= layer3grLimit) {
			int tabNum = gr.tableSelect[ireg];
			int sfbCnt = gr.regionCount[ireg++];
			int codebook = TABINDEX[tabNum];
			int linbits = LINBITS[tabNum];
			if (linbits != 0) {
				do {
					np = sfb[sfbI++] / 2;
					pairsToDecode = Math.min(bigValCnt, np);
					one = scf[scfI++];
					do {
						int w = 5;
						int leaf = TABS[codebook + (cache >>> (32 - w))];
						if (((next - bufBase) * 8 - 24 + sh) > layer3grLimit) break;
						while (leaf < 0) {
							cache <<= w;
							sh += w;
							w = leaf & 7;
							leaf = TABS[codebook + (cache >>> (32 - w)) - (leaf >> 3)];
						}
						cache <<= (leaf >> 8);
						sh += (leaf >> 8);

						for (int j = 0; j < 2; j++, d++, leaf >>= 4) {
							int lsb = leaf & 0x0F;
							if (lsb == 15) {
								lsb += cache >>> (32 - linbits);
								cache <<= linbits;
								sh += linbits;
								while (sh >= 0 && next < end) {
									cache |= (buf[next++] & 0xFF) << sh;
									sh -= 8;
								}
								dst[d] = one * pow43(lsb) * (cache < 0 ? -1 : 1);
							} else {
								dst[d] = POW43[16 + lsb - 16 * (cache >>> 31)] * one;
							}
							if (lsb != 0) {
								cache <<= 1;
								sh += 1;
							}
						}
						while (sh >= 0 && next < end) {
							cache |= (buf[next++] & 0xFF) << sh;
							sh -= 8;
						}
					} while (--pairsToDecode != 0);
				} while ((bigValCnt -= np) > 0 && --sfbCnt >= 0);
			} else {
				do {
					np = sfb[sfbI++] / 2;
					pairsToDecode = Math.min(bigValCnt, np);
					one = scf[scfI++];
					do {
						int w = 5;
						int leaf = TABS[codebook + (cache >>> (32 - w))];
						if (((next - bufBase) * 8 - 24 + sh) > layer3grLimit) break;
						while (leaf < 0) {
							cache <<= w;
							sh += w;
							w = leaf & 7;
							leaf = TABS[codebook + (cache >>> (32 - w)) - (leaf >> 3)];
						}
						cache <<= (leaf >> 8);
						sh += (leaf >> 8);

						for (int j = 0; j < 2; j++, d++, leaf >>= 4) {
							int lsb = leaf & 0x0F;
							dst[d] = POW43[16 + lsb - 16 * (cache >>> 31)] * one;
							if (lsb != 0) {
								cache <<= 1;
								sh += 1;
							}
						}
						while (sh >= 0 && next < end) {
							cache |= (buf[next++] & 0xFF) << sh;
							sh -= 8;
						}
					} while (--pairsToDecode != 0);
				} while ((bigValCnt -= np) > 0 && --sfbCnt >= 0);
			}
		}

		int[] codebookCount1 = gr.count1Table != 0 ? TAB33 : TAB32;
		for (np = 1 - bigValCnt;; d += 4) {
			int leaf = codebookCount1[cache >>> 28];
			if ((leaf & 8) == 0) {
				leaf = codebookCount1[(leaf >> 3) + ((cache << 4) >>> (32 - (leaf & 3)))];
			}
			cache <<= (leaf & 7);
			sh += (leaf & 7);
			if (((next - bufBase) * 8 - 24 + sh) > layer3grLimit) break;
			if (--np == 0) {
				np = sfb[sfbI++] / 2;
				if (np == 0) break;
				one = scf[scfI++];
			}
			if ((leaf & 128) != 0) {
				dst[d] = cache < 0 ? -one : one;
				cache <<= 1;
				sh += 1;
			}
			if ((leaf & 64) != 0) {
				dst[d + 1] = cache < 0 ? -one : one;
				cache <<= 1;
				sh += 1;
			}
			if (--np == 0) {
				np = sfb[sfbI++] / 2;
				if (np == 0) break;
				one = scf[scfI++];
			}
			if ((leaf & 32) != 0) {
				dst[d + 2] = cache < 0 ? -one : one;
				cache <<= 1;
				sh += 1;
			}
			if ((leaf & 16) != 0) {
				dst[d + 3] = cache < 0 ? -one : one;
				cache <<= 1;
				sh += 1;
			}
			while (sh >= 0 && next < end) {
				cache |= (buf[next++] & 0xFF) << sh;
				sh -= 8;
			}
		}

		bs.pos = layer3grLimit;
	}

	private static void midsideStereo(float[] g, int left, int n) {
		int right = left + 576;
		for (int i = 0; i < n; i++) {
			float a = g[left + i];
			float b = g[right + i];
			g[left + i] = a + b;
			g[right + i] = a - b;
		}
	}

	private static void intensityStereoBand(float[] g, int left, int n, float kl, float kr) {
		for (int i = 0; i < n; i++) {
			g[left + i + 576] = g[left + i] * kr;
			g[left + i] = g[left + i] * kl;
		}
	}

	private static void stereoTopBand(float[] g, int right, int[] sfb, int nbands, int[] maxBand) {
		maxBand[0] = maxBand[1] = maxBand[2] = -1;
		for (int i = 0; i < nbands; i++) {
			for (int k = 0; k < sfb[i]; k += 2) {
				if (g[right + k] != 0 || g[right + k + 1] != 0) {
					maxBand[i % 3] = i;
					break;
				}
			}
			right += sfb[i];
		}
	}

	private static void stereoProcess(float[] g, int left, int[] istPos, int[] sfb, byte[] hdr, int ho, int[] maxBand, int mpeg2Sh) {
		boolean mpeg1 = testMpeg1(hdr, ho);
		boolean ms = testMsStereo(hdr, ho);
		int maxPos = mpeg1 ? 7 : 64;

		for (int i = 0; sfb[i] != 0; i++) {
			int ipos = istPos[i];
			if (i > maxBand[i % 3] && ipos < maxPos) {
				float kl;
				float kr;
				float s = ms ? 1.41421356f : 1;
				if (mpeg1) {
					kl = PAN[2 * ipos];
					kr = PAN[2 * ipos + 1];
				} else {
					kl = 1;
					kr = ldexpQ2(1, (ipos + 1) >> 1 << mpeg2Sh);
					if ((ipos & 1) != 0) {
						kl = kr;
						kr = 1;
					}
				}
				intensityStereoBand(g, left, sfb[i], kl * s, kr * s);
			} else if (ms) {
				midsideStereo(g, left, sfb[i]);
			}
			left += sfb[i];
		}
	}

	private void intensityStereo(float[] g, int[] istPos, GrInfo gr, GrInfo grRight, byte[] hdr, int ho) {
		int nSfb = gr.nLongSfb + gr.nShortSfb;
		int maxBlocks = gr.nShortSfb != 0 ? 3 : 1;

		stereoTopBand(g, 576, gr.sfbtab, nSfb, maxBand);
		if (gr.nLongSfb != 0) {
			maxBand[0] = maxBand[1] = maxBand[2] = Math.max(Math.max(maxBand[0], maxBand[1]), maxBand[2]);
		}
		for (int i = 0; i < maxBlocks; i++) {
			int defaultPos = testMpeg1(hdr, ho) ? 3 : 0;
			int itop = nSfb - maxBlocks + i;
			int prev = itop - maxBlocks;
			istPos[itop] = maxBand[i] >= prev ? defaultPos : istPos[prev];
		}
		stereoProcess(g, 0, istPos, gr.sfbtab, hdr, ho, maxBand, grRight.scalefacCompress & 1);
	}

	private static void reorder(float[] g, int base, float[] scratch, int[] sfb, int sfbOff) {
		int src = base;
		int dst = 0;
		int len;
		for (; (len = sfb[sfbOff]) != 0; sfbOff += 3, src += 2 * len) {
			for (int i = 0; i < len; i++, src++) {
				scratch[dst++] = g[src];
				scratch[dst++] = g[src + len];
				scratch[dst++] = g[src + 2 * len];
			}
		}
		System.arraycopy(scratch, 0, g, base, dst);
	}

	private static void antialias(float[] g, int base, int nbands) {
		for (; nbands > 0; nbands--, base += 18) {
			for (int i = 0; i < 8; i++) {
				float u = g[base + 18 + i];
				float d = g[base + 17 - i];
				g[base + 18 + i] = u * AA[0][i] - d * AA[1][i];
				g[base + 17 - i] = u * AA[1][i] + d * AA[0][i];
			}
		}
	}

	private static void dct39(float[] y) {
		float s0, s1, s2, s3, s4, s5, s6, s7, s8, t0, t2, t4;

		s0 = y[0];
		s2 = y[2];
		s4 = y[4];
		s6 = y[6];
		s8 = y[8];
		t0 = s0 + s6 * 0.5f;
		s0 -= s6;
		t4 = (s4 + s2) * 0.93969262f;
		t2 = (s8 + s2) * 0.76604444f;
		s6 = (s4 - s8) * 0.17364818f;
		s4 += s8 - s2;

		s2 = s0 - s4 * 0.5f;
		y[4] = s4 + s0;
		s8 = t0 - t2 + s6;
		s0 = t0 - t4 + t2;
		s4 = t0 + t4 - s6;

		s1 = y[1];
		s3 = y[3];
		s5 = y[5];
		s7 = y[7];

		s3 *= 0.86602540f;
		t0 = (s5 + s1) * 0.98480775f;
		t4 = (s5 - s7) * 0.34202014f;
		t2 = (s1 + s7) * 0.64278761f;
		s1 = (s1 - s5 - s7) * 0.86602540f;

		s5 = t0 - s3 - t2;
		s7 = t4 - s3 - t0;
		s3 = t4 + s3 - t2;

		y[0] = s4 - s7;
		y[1] = s2 + s1;
		y[2] = s0 - s3;
		y[3] = s8 + s5;
		y[5] = s8 - s5;
		y[6] = s0 + s3;
		y[7] = s2 - s1;
		y[8] = s4 + s7;
	}

	private void imdct36(float[] g, int base, float[] overlap, int ov, float[] window, int nbands) {
		for (int j = 0; j < nbands; j++, base += 18, ov += 9) {
			co[0] = -g[base];
			si[0] = g[base + 17];
			for (int i = 0; i < 4; i++) {
				si[8 - 2 * i] = g[base + 4 * i + 1] - g[base + 4 * i + 2];
				co[1 + 2 * i] = g[base + 4 * i + 1] + g[base + 4 * i + 2];
				si[7 - 2 * i] = g[base + 4 * i + 4] - g[base + 4 * i + 3];
				co[2 + 2 * i] = -(g[base + 4 * i + 3] + g[base + 4 * i + 4]);
			}
			dct39(co);
			dct39(si);

			si[1] = -si[1];
			si[3] = -si[3];
			si[5] = -si[5];
			si[7] = -si[7];

			for (int i = 0; i < 9; i++) {
				float ovl = overlap[ov + i];
				float sum = co[i] * TWID9[9 + i] + si[i] * TWID9[i];
				overlap[ov + i] = co[i] * TWID9[i] - si[i] * TWID9[9 + i];
				g[base + i] = ovl * window[i] - sum * window[9 + i];
				g[base + 17 - i] = ovl * window[9 + i] + sum * window[i];
			}
		}
	}

	private static void idct3(float x0, float x1, float x2, float[] dst) {
		float m1 = x1 * 0.86602540f;
		float a1 = x0 - x2 * 0.5f;
		dst[1] = x0 + x2;
		dst[0] = a1 + m1;
		dst[2] = a1 - m1;
	}

	private void imdct12(float[] x, int xo, float[] dst, int d, float[] overlap, int ov) {
		float[] c3 = co;
		float[] s3 = si;
		idct3(-x[xo], x[xo + 6] + x[xo + 3], x[xo + 12] + x[xo + 9], c3);
		idct3(x[xo + 15], x[xo + 12] - x[xo + 9], x[xo + 6] - x[xo + 3], s3);
		s3[1] = -s3[1];

		for (int i = 0; i < 3; i++) {
			float ovl = overlap[ov + i];
			float sum = c3[i] * TWID3[3 + i] + s3[i] * TWID3[i];
			overlap[ov + i] = c3[i] * TWID3[i] - s3[i] * TWID3[3 + i];
			dst[d + i] = ovl * TWID3[2 - i] - sum * TWID3[5 - i];
			dst[d + 5 - i] = ovl * TWID3[5 - i] + sum * TWID3[2 - i];
		}
	}

	private void imdctShort(float[] g, int base, float[] overlap, int ov, int nbands) {
		for (; nbands > 0; nbands--, ov += 9, base += 18) {
			System.arraycopy(g, base, tmp18, 0, 18);
			System.arraycopy(overlap, ov, g, base, 6);
			imdct12(tmp18, 0, g, base + 6, overlap, ov + 6);
			imdct12(tmp18, 1, g, base + 12, overlap, ov + 6);
			imdct12(tmp18, 2, overlap, ov, overlap, ov + 6);
		}
	}

	private static void changeSign(float[] g, int base) {
		base += 18;
		for (int b = 0; b < 32; b += 2, base += 36) {
			for (int i = 1; i < 18; i += 2) g[base + i] = -g[base + i];
		}
	}

	private void imdctGr(float[] g, int base, float[] overlap, int ov, int blockType, int nLongBands) {
		if (nLongBands != 0) {
			imdct36(g, base, overlap, ov, MDCT_WINDOW[0], nLongBands);
			base += 18 * nLongBands;
			ov += 9 * nLongBands;
		}
		if (blockType == SHORT_BLOCK_TYPE) {
			imdctShort(g, base, overlap, ov, 32 - nLongBands);
		} else {
			imdct36(g, base, overlap, ov, MDCT_WINDOW[blockType == STOP_BLOCK_TYPE ? 1 : 0], 32 - nLongBands);
		}
	}

	private void saveReservoir() {
		int pos = (bs.pos + 7) / 8;
		int remains = bs.limit / 8 - pos;
		if (remains > MAX_BITRESERVOIR_BYTES) {
			pos += remains - MAX_BITRESERVOIR_BYTES;
			remains = MAX_BITRESERVOIR_BYTES;
		}
		if (remains > 0) System.arraycopy(maindata, pos, reservBuf, 0, remains);
		reserv = Math.max(0, remains);
	}

	private boolean restoreReservoir(Bits frame, int mainDataBegin) {
		int frameBytes = (frame.limit - frame.pos) / 8;
		int bytesHave = Math.min(reserv, mainDataBegin);
		System.arraycopy(reservBuf, Math.max(0, reserv - mainDataBegin), maindata, 0, bytesHave);
		System.arraycopy(frame.buf, frame.base + frame.pos / 8, maindata, bytesHave, frameBytes);
		bs.init(maindata, 0, bytesHave + frameBytes);
		return reserv >= mainDataBegin;
	}

	private void decodeGranule(int gi, int nch) {
		for (int ch = 0; ch < nch; ch++) {
			int layer3grLimit = bs.pos + grInfo[gi + ch].part23Length;
			decodeScalefactors(header, 0, istPos[ch], bs, grInfo[gi + ch], scf, ch);
			huffman(grbuf, ch * 576, bs, grInfo[gi + ch], scf, layer3grLimit);
		}

		if (testIStereo(header, 0)) {
			intensityStereo(grbuf, istPos[1], grInfo[gi], grInfo[gi + 1], header, 0);
		} else if (isMsStereo(header, 0)) {
			midsideStereo(grbuf, 0, 576);
		}

		for (int ch = 0; ch < nch; ch++) {
			GrInfo gr = grInfo[gi + ch];
			int aaBands = 31;
			int nLongBands = (gr.mixedBlockFlag != 0 ? 2 : 0) << (getMySampleRate(header, 0) == 2 ? 1 : 0);

			if (gr.nShortSfb != 0) {
				aaBands = nLongBands - 1;
				reorder(grbuf, ch * 576 + nLongBands * 18, syn, gr.sfbtab, gr.nLongSfb);
			}

			antialias(grbuf, ch * 576, aaBands);
			imdctGr(grbuf, ch * 576, mdctOverlap, ch * 288, gr.blockType, nLongBands);
			changeSign(grbuf, ch * 576);
		}
	}

	// ------------------------------------------------------------------ polyphase synthesis

	private void dctII(float[] g, int base, int n) {
		float[] t = dctT;
		for (int k = 0; k < n; k++) {
			int y = base + k;
			for (int i = 0; i < 8; i++) {
				float x0 = g[y + i * 18];
				float x1 = g[y + (15 - i) * 18];
				float x2 = g[y + (16 + i) * 18];
				float x3 = g[y + (31 - i) * 18];
				float t0 = x0 + x3;
				float t1 = x1 + x2;
				float t2 = (x1 - x2) * SEC[3 * i];
				float t3 = (x0 - x3) * SEC[3 * i + 1];
				t[i] = t0 + t1;
				t[i + 8] = (t0 - t1) * SEC[3 * i + 2];
				t[i + 16] = t3 + t2;
				t[i + 24] = (t3 - t2) * SEC[3 * i + 2];
			}
			for (int i = 0, x = 0; i < 4; i++, x += 8) {
				float x0 = t[x], x1 = t[x + 1], x2 = t[x + 2], x3 = t[x + 3], x4 = t[x + 4], x5 = t[x + 5], x6 = t[x + 6], x7 = t[x + 7], xt;
				xt = x0 - x7;
				x0 += x7;
				x7 = x1 - x6;
				x1 += x6;
				x6 = x2 - x5;
				x2 += x5;
				x5 = x3 - x4;
				x3 += x4;
				x4 = x0 - x3;
				x0 += x3;
				x3 = x1 - x2;
				x1 += x2;
				t[x] = x0 + x1;
				t[x + 4] = (x0 - x1) * 0.70710677f;
				x5 = x5 + x6;
				x6 = (x6 + x7) * 0.70710677f;
				x7 = x7 + xt;
				x3 = (x3 + x4) * 0.70710677f;
				x5 -= x7 * 0.198912367f; /* rotate by PI/8 */
				x7 += x5 * 0.382683432f;
				x5 -= x7 * 0.198912367f;
				x0 = xt - x6;
				xt += x6;
				t[x + 1] = (xt + x7) * 0.50979561f;
				t[x + 2] = (x4 + x3) * 0.54119611f;
				t[x + 3] = (x0 - x5) * 0.60134488f;
				t[x + 5] = (x0 + x5) * 0.89997619f;
				t[x + 6] = (x4 - x3) * 1.30656302f;
				t[x + 7] = (xt - x7) * 2.56291556f;
			}
			for (int i = 0; i < 7; i++, y += 4 * 18) {
				g[y] = t[i];
				g[y + 18] = t[16 + i] + t[24 + i] + t[24 + i + 1];
				g[y + 2 * 18] = t[8 + i] + t[8 + i + 1];
				g[y + 3 * 18] = t[16 + i + 1] + t[24 + i] + t[24 + i + 1];
			}
			g[y] = t[7];
			g[y + 18] = t[16 + 7] + t[24 + 7];
			g[y + 2 * 18] = t[8 + 7];
			g[y + 3 * 18] = t[24 + 7];
		}
	}

	private static short scalePcm(float sample) {
		if (sample >= 32766.5) return (short) 32767;
		if (sample <= -32767.5) return (short) -32768;
		short s = (short) (sample + .5f);
		s -= (s < 0) ? 1 : 0; /* away from zero, to be compliant */
		return s;
	}

	private static void synthPair(short[] pcm, int p, int nch, float[] lins, int z) {
		float a;
		a = (lins[z + 14 * 64] - lins[z]) * 29;
		a += (lins[z + 64] + lins[z + 13 * 64]) * 213;
		a += (lins[z + 12 * 64] - lins[z + 2 * 64]) * 459;
		a += (lins[z + 3 * 64] + lins[z + 11 * 64]) * 2037;
		a += (lins[z + 10 * 64] - lins[z + 4 * 64]) * 5153;
		a += (lins[z + 5 * 64] + lins[z + 9 * 64]) * 6574;
		a += (lins[z + 8 * 64] - lins[z + 6 * 64]) * 37489;
		a += lins[z + 7 * 64] * 75038;
		pcm[p] = scalePcm(a);

		z += 2;
		a = lins[z + 14 * 64] * 104;
		a += lins[z + 12 * 64] * 1567;
		a += lins[z + 10 * 64] * 9727;
		a += lins[z + 8 * 64] * 64019;
		a += lins[z + 6 * 64] * -9975;
		a += lins[z + 4 * 64] * -45;
		a += lins[z + 2 * 64] * 146;
		a += lins[z] * -5;
		pcm[p + 16 * nch] = scalePcm(a);
	}

	private final float[] synA = new float[4];
	private final float[] synB = new float[4];

	private void synth(float[] g, int xl, short[] pcm, int dstl, int nch, float[] lins, int l) {
		int xr = xl + 576 * (nch - 1);
		int dstr = dstl + (nch - 1);
		int zlin = l + 15 * 64;
		int w = 0;
		float[] a = synA;
		float[] b = synB;

		lins[zlin + 4 * 15] = g[xl + 18 * 16];
		lins[zlin + 4 * 15 + 1] = g[xr + 18 * 16];
		lins[zlin + 4 * 15 + 2] = g[xl];
		lins[zlin + 4 * 15 + 3] = g[xr];

		lins[zlin + 4 * 31] = g[xl + 1 + 18 * 16];
		lins[zlin + 4 * 31 + 1] = g[xr + 1 + 18 * 16];
		lins[zlin + 4 * 31 + 2] = g[xl + 1];
		lins[zlin + 4 * 31 + 3] = g[xr + 1];

		synthPair(pcm, dstr, nch, lins, l + 4 * 15 + 1);
		synthPair(pcm, dstr + 32 * nch, nch, lins, l + 4 * 15 + 64 + 1);
		synthPair(pcm, dstl, nch, lins, l + 4 * 15);
		synthPair(pcm, dstl + 32 * nch, nch, lins, l + 4 * 15 + 64);

		for (int i = 14; i >= 0; i--) {
			lins[zlin + 4 * i] = g[xl + 18 * (31 - i)];
			lins[zlin + 4 * i + 1] = g[xr + 18 * (31 - i)];
			lins[zlin + 4 * i + 2] = g[xl + 1 + 18 * (31 - i)];
			lins[zlin + 4 * i + 3] = g[xr + 1 + 18 * (31 - i)];
			lins[zlin + 4 * (i + 16)] = g[xl + 1 + 18 * (1 + i)];
			lins[zlin + 4 * (i + 16) + 1] = g[xr + 1 + 18 * (1 + i)];
			lins[zlin + 4 * (i - 16) + 2] = g[xl + 18 * (1 + i)];
			lins[zlin + 4 * (i - 16) + 3] = g[xr + 18 * (1 + i)];

			for (int k = 0; k < 8; k++) {
				float w0 = WIN[w++];
				float w1 = WIN[w++];
				int vz = zlin + 4 * i - k * 64;
				int vy = zlin + 4 * i - (15 - k) * 64;
				if (k == 0) {
					for (int j = 0; j < 4; j++) {
						b[j] = lins[vz + j] * w1 + lins[vy + j] * w0;
						a[j] = lins[vz + j] * w0 - lins[vy + j] * w1;
					}
				} else if ((k & 1) != 0) {
					for (int j = 0; j < 4; j++) {
						b[j] += lins[vz + j] * w1 + lins[vy + j] * w0;
						a[j] += lins[vy + j] * w1 - lins[vz + j] * w0;
					}
				} else {
					for (int j = 0; j < 4; j++) {
						b[j] += lins[vz + j] * w1 + lins[vy + j] * w0;
						a[j] += lins[vz + j] * w0 - lins[vy + j] * w1;
					}
				}
			}

			pcm[dstr + (15 - i) * nch] = scalePcm(a[1]);
			pcm[dstr + (17 + i) * nch] = scalePcm(b[1]);
			pcm[dstl + (15 - i) * nch] = scalePcm(a[0]);
			pcm[dstl + (17 + i) * nch] = scalePcm(b[0]);
			pcm[dstr + (47 - i) * nch] = scalePcm(a[3]);
			pcm[dstr + (49 + i) * nch] = scalePcm(b[3]);
			pcm[dstl + (47 - i) * nch] = scalePcm(a[2]);
			pcm[dstl + (49 + i) * nch] = scalePcm(b[2]);
		}
	}

	private void synthGranule(int nbands, int nch, short[] pcm, int p) {
		for (int i = 0; i < nch; i++) dctII(grbuf, 576 * i, nbands);

		System.arraycopy(qmfState, 0, syn, 0, 15 * 64);
		Arrays.fill(syn, 15 * 64, 15 * 64 + 64 * nbands, 0);

		for (int i = 0; i < nbands; i += 2) {
			synth(grbuf, i, pcm, p + 32 * nch * i, nch, syn, i * 64);
		}
		if (nch == 1) {
			for (int i = 0; i < 15 * 64; i += 2) qmfState[i] = syn[nbands * 64 + i];
		} else {
			System.arraycopy(syn, nbands * 64, qmfState, 0, 15 * 64);
		}
	}

	// ------------------------------------------------------------------ finding frames

	private static boolean hdrIsNullOrTag(byte[] m, int o, int bytesLeft) {
		boolean isNull = m[o] == 0 && m[o + 1] == 0 && m[o + 2] == 0 && m[o + 3] == 0;
		boolean id3v1 = bytesLeft == 128 && m[o] == 'T' && m[o + 1] == 'A' && m[o + 2] == 'G';
		return isNull || id3v1;
	}

	private static boolean matchFrame(byte[] m, int hdr, int mp3Bytes, int frameBytes) {
		int i = 0;
		for (int nmatch = 0; nmatch < MAX_FRAME_SYNC_MATCHES; nmatch++) {
			i += hdrFrameBytes(m, hdr + i, frameBytes) + hdrPadding(m, hdr + i);
			if (i + HDR_SIZE > mp3Bytes) return nmatch > 0;
			if (hdrIsNullOrTag(m, hdr + i, mp3Bytes - i)) return nmatch > 0;
			if (!hdrCompare(m, hdr, m, hdr + i)) return false;
		}
		return true;
	}

	/** Result of {@link #findFrame}: the frame's length including padding, 0 when none was found. */
	private int foundFrameBytes;

	private int findFrame(byte[] m, int off, int mp3Bytes) {
		for (int i = 0; i < mp3Bytes - HDR_SIZE; i++) {
			int p = off + i;
			if (hdrValid(m, p)) {
				int frameBytes = hdrFrameBytes(m, p, freeFormatBytes);
				int frameAndPadding = frameBytes + hdrPadding(m, p);

				for (int k = HDR_SIZE; frameBytes == 0 && k < MAX_FREE_FORMAT_FRAME_SIZE && i + 2 * k < mp3Bytes - HDR_SIZE; k++) {
					if (hdrCompare(m, p, m, p + k)) {
						int fb = k - hdrPadding(m, p);
						int nextfb = fb + hdrPadding(m, p + k);
						if (i + k + nextfb + HDR_SIZE > mp3Bytes || !hdrCompare(m, p, m, p + k + nextfb)) continue;
						frameAndPadding = k;
						frameBytes = fb;
						freeFormatBytes = fb;
					}
				}
				if ((frameBytes != 0 && i + frameAndPadding <= mp3Bytes && matchFrame(m, p, mp3Bytes - i, frameBytes))
					|| (i == 0 && frameAndPadding == mp3Bytes)) {
					foundFrameBytes = frameAndPadding;
					return i;
				}
				freeFormatBytes = 0;
			}
		}
		foundFrameBytes = 0;
		return mp3Bytes;
	}

	/**
	 * Decodes the next frame in {@code mp3[off..off+mp3Bytes)}.
	 *
	 * @param pcm  receives 16-bit samples, channels interleaved; at least {@link #MAX_SAMPLES_PER_FRAME} long.
	 *             Null only reads the header.
	 * @param info receives the frame's details; {@link FrameInfo#frameBytes} is always the number of bytes to
	 *             move forward, also when 0 is returned
	 * @return samples per channel written to {@code pcm}; 0 when the window holds no whole frame, the frame
	 *         could not be decoded (its bytes are still skipped) or it is not Layer III
	 */
	public int decodeFrame(byte[] mp3, int off, int mp3Bytes, short[] pcm, FrameInfo info) {
		int i = 0;
		int frameSize = 0;
		boolean success = true;
		for (int[] row : istPos) Arrays.fill(row, 0);

		if (mp3Bytes > 4 && (header[0] & 0xFF) == 0xff && hdrCompare(header, 0, mp3, off)) {
			frameSize = hdrFrameBytes(mp3, off, freeFormatBytes) + hdrPadding(mp3, off);
			if (frameSize != mp3Bytes && (frameSize + HDR_SIZE > mp3Bytes || !hdrCompare(mp3, off, mp3, off + frameSize))) {
				frameSize = 0;
			}
		}
		if (frameSize == 0) {
			reset();
			i = findFrame(mp3, off, mp3Bytes);
			frameSize = foundFrameBytes;
			if (frameSize == 0 || i + frameSize > mp3Bytes) {
				info.frameBytes = i;
				return 0;
			}
		}

		int hdr = off + i;
		System.arraycopy(mp3, hdr, header, 0, HDR_SIZE);
		info.frameBytes = i + frameSize;
		info.frameOffset = i;
		info.channels = isMono(mp3, hdr) ? 1 : 2;
		info.hz = hdrSampleRateHz(mp3, hdr);
		info.layer = 4 - getLayer(mp3, hdr);
		info.bitrateKbps = hdrBitrateKbps(mp3, hdr);

		if (pcm == null) return hdrFrameSamples(mp3, hdr);
		if (info.layer != 3) return 0;

		try {
			bsFrame.init(mp3, hdr + HDR_SIZE, frameSize - HDR_SIZE);
			if (isCrc(mp3, hdr)) bsFrame.get(16);

			int mainDataBegin = readSideInfo(bsFrame, mp3, hdr);
			if (mainDataBegin < 0 || bsFrame.pos > bsFrame.limit) {
				header[0] = 0;
				return 0;
			}
			success = restoreReservoir(bsFrame, mainDataBegin);
			if (success) {
				int p = 0;
				int granules = testMpeg1(mp3, hdr) ? 2 : 1;
				for (int igr = 0; igr < granules; igr++, p += 576 * info.channels) {
					Arrays.fill(grbuf, 0);
					decodeGranule(igr * info.channels, info.channels);
					synthGranule(18, info.channels, pcm, p);
				}
			}
			saveReservoir();
		} catch (ArrayIndexOutOfBoundsException corrupt) {
			// A damaged frame sent a table lookup out of range: drop it and resynchronise on the next one.
			reset();
			return 0;
		}
		return success ? hdrFrameSamples(header, 0) : 0;
	}
}
