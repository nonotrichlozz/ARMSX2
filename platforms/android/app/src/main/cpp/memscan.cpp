// SPDX-FileCopyrightText: 2026 ARMSX2 Contributors
// SPDX-License-Identifier: GPL-3.0+

// Fork memory tool (see PANNEAU-ECRAN-BAS.md): finds where a game keeps a value by scanning the EE
// main RAM for 32-bit floats and narrowing the candidates down scan after scan, as cheat finders do.
// The app side is com.armsx2.MemScan / MemoryToolView (MemoryTool.kt).
//
// READ ONLY. Nothing here writes to the emulated machine: its RAM is only read, through a const
// pointer, and the scan keeps its state in buffers of its own.
//
// The state is one copy of the 32 MB (every word as it was at the last scan) and one bit per word
// for "still a candidate". A scan runs on the calling thread, which the app makes a low-priority
// background thread: no emulator thread waits for it, and the game keeps running while it reads. A
// word that changes during a scan is compared on whichever side of the change it was read, which
// does not matter when looking for a value that keeps moving.

#include <jni.h>

#include <bit>
#include <cmath>
#include <cstring>
#include <mutex>
#include <vector>

#include "common/Pcsx2Defs.h"
#include "pcsx2/MemoryTypes.h"
#include "pcsx2/VMManager.h"

namespace
{
	constexpr u32 WORDS = Ps2MemSize::MainRam / 4;

	std::mutex s_lock;
	std::vector<u32> s_prev; // each word at the last scan
	std::vector<u64> s_bits; // one bit per word: still a candidate

	// Same numbers as com.armsx2.MemScan.
	enum : jint
	{
		CHANGED = 0,
		UNCHANGED = 1,
		INCREASED = 2,
		DECREASED = 3,
		EQUAL = 4,
	};

	// The game's RAM as words, or null when no game is running.
	const u32* Ram()
	{
		if (!eeMem || !VMManager::HasValidVM())
			return nullptr;
		return reinterpret_cast<const u32*>(eeMem->Main);
	}

	// One load of a word the EE thread may be writing at the same time.
	u32 Load(const u32* ram, u32 i)
	{
		return __atomic_load_n(&ram[i], __ATOMIC_RELAXED);
	}

	// Not NaN or infinite: those are never a position. Every other bit pattern is a float.
	bool Finite(u32 v)
	{
		return (v & 0x7F800000u) != 0x7F800000u;
	}

	// GT3 map fork: a stopped car is never quite still. Even with the brake held, its suspension moves
	// its position in the fourth decimal between two scans, so an exact compare lost x, y and z at
	// the first "N'a pas changé". Within 0.1 % of the last value (0.001 below 1) is the same value.
	constexpr bool Close(float f, float p)
	{
		const float d = f > p ? f - p : p - f;
		const float m = p < 0 ? -p : p;
		return d <= 0.001f * (m > 1.0f ? m : 1.0f);
	}
	// Read in GT3: a braked car between two scans, then two places on the track.
	static_assert(Close(-568.7877f, -568.7875f) && Close(25.5694f, 25.5695f) && Close(0.0005f, 0.0f));
	static_assert(!Close(-568.7875f, -546.845f) && !Close(1.01f, 1.0f) && !Close(0.01f, 0.0f));
} // namespace

// Starts over: every word holding a finite float is a candidate. Returns how many, or -1 with no game.
extern "C" JNIEXPORT jint JNICALL
Java_com_armsx2_MemScan_first(JNIEnv*, jclass)
{
	std::lock_guard lock(s_lock);
	const u32* ram = Ram();
	if (!ram)
		return -1;
	s_prev.resize(WORDS);
	std::memcpy(s_prev.data(), ram, Ps2MemSize::MainRam);
	s_bits.assign(WORDS / 64, 0);
	jint n = 0;
	for (u32 i = 0; i < WORDS; i++)
	{
		if (Finite(s_prev[i]))
		{
			s_bits[i / 64] |= u64(1) << (i % 64);
			n++;
		}
	}
	return n;
}

// Keeps the candidates whose value now passes `mode` against the last scan, and remembers their
// value for the next one. Returns how many are left, -1 with no game, -2 before a first scan.
extern "C" JNIEXPORT jint JNICALL
Java_com_armsx2_MemScan_next(JNIEnv*, jclass, jint mode, jfloat target, jfloat tolerance)
{
	std::lock_guard lock(s_lock);
	if (s_bits.empty())
		return -2;
	const u32* ram = Ram();
	if (!ram)
		return -1;
	jint n = 0;
	for (u32 w = 0; w < s_bits.size(); w++)
	{
		u64 keep = 0;
		for (u64 bits = s_bits[w]; bits; bits &= bits - 1)
		{
			const int b = std::countr_zero(bits);
			const u32 i = w * 64 + b;
			const u32 now = Load(ram, i);
			const u32 was = s_prev[i];
			const float f = std::bit_cast<float>(now);
			const float p = std::bit_cast<float>(was);
			bool ok;
			switch (mode)
			{
				case CHANGED: ok = !Close(f, p); break;
				case UNCHANGED: ok = Close(f, p); break;
				case INCREASED: ok = f > p; break;
				case DECREASED: ok = f < p; break;
				default: ok = std::fabs(f - target) <= tolerance; break;
			}
			if (ok && Finite(now))
			{
				keep |= u64(1) << b;
				s_prev[i] = now;
				n++;
			}
		}
		s_bits[w] = keep;
	}
	return n;
}

// The byte addresses of the first `max` candidates, lowest first.
extern "C" JNIEXPORT jintArray JNICALL
Java_com_armsx2_MemScan_list(JNIEnv* env, jclass, jint max)
{
	std::vector<jint> out;
	{
		std::lock_guard lock(s_lock);
		for (u32 w = 0; w < s_bits.size() && static_cast<jint>(out.size()) < max; w++)
			for (u64 bits = s_bits[w]; bits && static_cast<jint>(out.size()) < max; bits &= bits - 1)
				out.push_back(static_cast<jint>((w * 64 + std::countr_zero(bits)) * 4));
	}
	jintArray arr = env->NewIntArray(static_cast<jsize>(out.size()));
	if (arr && !out.empty())
		env->SetIntArrayRegion(arr, 0, static_cast<jsize>(out.size()), out.data());
	return arr;
}

// The float at each address now. NaN where there is nothing to read: no game, or a bad address.
extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_armsx2_MemScan_read(JNIEnv* env, jclass, jintArray addresses)
{
	const jsize n = env->GetArrayLength(addresses);
	std::vector<jint> addr(n);
	if (n)
		env->GetIntArrayRegion(addresses, 0, n, addr.data());
	std::vector<jfloat> out(n, NAN);
	if (const u32* ram = Ram())
	{
		for (jsize i = 0; i < n; i++)
		{
			const u32 a = static_cast<u32>(addr[i]);
			if (a < Ps2MemSize::MainRam && (a & 3) == 0)
				out[i] = std::bit_cast<float>(Load(ram, a / 4));
		}
	}
	jfloatArray arr = env->NewFloatArray(n);
	if (arr && n)
		env->SetFloatArrayRegion(arr, 0, n, out.data());
	return arr;
}

// Drops the scan and gives its 33 MB back.
extern "C" JNIEXPORT void JNICALL
Java_com_armsx2_MemScan_reset(JNIEnv*, jclass)
{
	std::lock_guard lock(s_lock);
	std::vector<u32>().swap(s_prev);
	std::vector<u64>().swap(s_bits);
}
