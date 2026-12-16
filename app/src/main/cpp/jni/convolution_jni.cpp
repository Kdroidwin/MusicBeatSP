#include <jni.h>

#include <algorithm>
#include <cmath>
#include <complex>
#include <cstdint>
#include <memory>
#include <vector>

namespace {

constexpr int kBlockSize = 256;
constexpr int kFftSize = kBlockSize * 2;
constexpr int kMaximumTaps = 32768;
constexpr float kPi = 3.14159265358979323846f;

using Complex = std::complex<float>;

void fft(std::vector<Complex>& values, bool inverse) {
    const int size = static_cast<int>(values.size());
    for (int i = 1, j = 0; i < size; ++i) {
        int bit = size >> 1;
        for (; (j & bit) != 0; bit >>= 1) j ^= bit;
        j ^= bit;
        if (i < j) std::swap(values[i], values[j]);
    }

    for (int length = 2; length <= size; length <<= 1) {
        const float angle = (inverse ? 2.0f : -2.0f) * kPi / static_cast<float>(length);
        const Complex step(std::cos(angle), std::sin(angle));
        const int half = length >> 1;
        for (int start = 0; start < size; start += length) {
            Complex twiddle(1.0f, 0.0f);
            for (int offset = 0; offset < half; ++offset) {
                const Complex even = values[start + offset];
                const Complex odd = values[start + offset + half] * twiddle;
                values[start + offset] = even + odd;
                values[start + offset + half] = even - odd;
                twiddle *= step;
            }
        }
    }

    if (inverse) {
        const float scale = 1.0f / static_cast<float>(size);
        for (auto& value : values) value *= scale;
    }
}

std::vector<float> resample(const std::vector<float>& source, int sourceRate, int outputRate) {
    if (sourceRate == outputRate) return source;
    const auto outputCount = static_cast<int>(std::llround(
        static_cast<double>(source.size()) * outputRate / sourceRate));
    if (outputCount <= 0 || outputCount > kMaximumTaps) return {};
    std::vector<float> output(static_cast<size_t>(outputCount));
    for (int index = 0; index < outputCount; ++index) {
        const double sourcePosition = static_cast<double>(index) * sourceRate / outputRate;
        const auto left = std::min(static_cast<size_t>(sourcePosition), source.size() - 1);
        const auto right = std::min(left + 1, source.size() - 1);
        const float fraction = static_cast<float>(sourcePosition - left);
        output[static_cast<size_t>(index)] = source[left] + (source[right] - source[left]) * fraction;
    }
    return output;
}

struct Convolver {
    int channels = 0;
    int partitions = 0;
    int pendingFrames = 0;
    int outputRead = 0;
    int historyHead = -1;
    bool outputReady = true;
    std::vector<std::vector<Complex>> impulseSpectrum[2];
    std::vector<std::vector<Complex>> inputHistory;
    std::vector<std::vector<Complex>> work;
    std::vector<std::vector<Complex>> accumulated;
    std::vector<std::vector<float>> previousInput;
    std::vector<std::vector<float>> inputBlock;
    std::vector<std::vector<float>> outputBlock;

    bool configure(const std::vector<float>& left, const std::vector<float>& right, int channelCount) {
        if (left.empty() || right.empty() || left.size() > kMaximumTaps ||
            right.size() > kMaximumTaps || channelCount < 1 || channelCount > 2) return false;
        channels = channelCount;
        const auto tapCount = std::max(left.size(), right.size());
        partitions = static_cast<int>((tapCount + kBlockSize - 1) / kBlockSize);
        if (partitions <= 0 || partitions > kMaximumTaps / kBlockSize) return false;

        for (int side = 0; side < 2; ++side) {
            const auto& coefficients = side == 0 ? left : right;
            impulseSpectrum[side].assign(static_cast<size_t>(partitions), std::vector<Complex>(kFftSize));
            for (int partition = 0; partition < partitions; ++partition) {
                auto& transformed = impulseSpectrum[side][static_cast<size_t>(partition)];
                const size_t firstTap = static_cast<size_t>(partition * kBlockSize);
                const size_t count = std::min(static_cast<size_t>(kBlockSize), coefficients.size() - std::min(firstTap, coefficients.size()));
                for (size_t tap = 0; tap < count; ++tap) transformed[tap] = Complex(coefficients[firstTap + tap], 0.0f);
                fft(transformed, false);
            }
        }

        inputHistory.assign(static_cast<size_t>(channels), std::vector<Complex>(static_cast<size_t>(partitions * kFftSize)));
        work.assign(static_cast<size_t>(channels), std::vector<Complex>(kFftSize));
        accumulated.assign(static_cast<size_t>(channels), std::vector<Complex>(kFftSize));
        previousInput.assign(static_cast<size_t>(channels), std::vector<float>(kBlockSize));
        inputBlock.assign(static_cast<size_t>(channels), std::vector<float>(kBlockSize));
        outputBlock.assign(static_cast<size_t>(channels), std::vector<float>(kBlockSize));
        return true;
    }

    void reset() {
        pendingFrames = 0;
        outputRead = 0;
        historyHead = -1;
        outputReady = true;
        for (auto& channel : inputHistory) std::fill(channel.begin(), channel.end(), Complex{});
        for (auto& channel : previousInput) std::fill(channel.begin(), channel.end(), 0.0f);
        for (auto& channel : inputBlock) std::fill(channel.begin(), channel.end(), 0.0f);
        for (auto& channel : outputBlock) std::fill(channel.begin(), channel.end(), 0.0f);
    }

    void processBlock() {
        historyHead = (historyHead + 1) % partitions;
        for (int channel = 0; channel < channels; ++channel) {
            auto& transform = work[static_cast<size_t>(channel)];
            for (int frame = 0; frame < kBlockSize; ++frame) {
                transform[static_cast<size_t>(frame)] = Complex(previousInput[static_cast<size_t>(channel)][static_cast<size_t>(frame)], 0.0f);
                transform[static_cast<size_t>(kBlockSize + frame)] = Complex(inputBlock[static_cast<size_t>(channel)][static_cast<size_t>(frame)], 0.0f);
            }
            fft(transform, false);
            const size_t historyBase = static_cast<size_t>(historyHead * kFftSize);
            std::copy(transform.begin(), transform.end(), inputHistory[static_cast<size_t>(channel)].begin() + static_cast<std::ptrdiff_t>(historyBase));

            auto& sum = accumulated[static_cast<size_t>(channel)];
            std::fill(sum.begin(), sum.end(), Complex{});
            const auto side = static_cast<size_t>(channel & 1);
            for (int partition = 0; partition < partitions; ++partition) {
                int historyIndex = historyHead - partition;
                if (historyIndex < 0) historyIndex += partitions;
                const size_t inputBase = static_cast<size_t>(historyIndex * kFftSize);
                const auto& inputSpectrumForBlock = inputHistory[static_cast<size_t>(channel)];
                const auto& irSpectrum = impulseSpectrum[side][static_cast<size_t>(partition)];
                for (int bin = 0; bin < kFftSize; ++bin) {
                    sum[static_cast<size_t>(bin)] += irSpectrum[static_cast<size_t>(bin)] * inputSpectrumForBlock[inputBase + static_cast<size_t>(bin)];
                }
            }
            fft(sum, true);
            for (int frame = 0; frame < kBlockSize; ++frame) {
                const float value = sum[static_cast<size_t>(kBlockSize + frame)].real();
                outputBlock[static_cast<size_t>(channel)][static_cast<size_t>(frame)] = std::isfinite(value) ? value : 0.0f;
            }
            previousInput[static_cast<size_t>(channel)] = inputBlock[static_cast<size_t>(channel)];
        }
    }

    void process(float* samples, int sampleCount, int channelCount) {
        if (samples == nullptr || channelCount != channels || sampleCount < 0 || sampleCount % channels != 0) return;
        const int frameCount = sampleCount / channels;
        for (int frame = 0; frame < frameCount; ++frame) {
            for (int channel = 0; channel < channels; ++channel) {
                const size_t channelIndex = static_cast<size_t>(channel);
                float value = 0.0f;
                if (outputReady) value = outputBlock[channelIndex][static_cast<size_t>(outputRead)];
                inputBlock[channelIndex][static_cast<size_t>(pendingFrames)] = samples[frame * channels + channel];
                samples[frame * channels + channel] = value;
            }
            ++pendingFrames;
            ++outputRead;
            if (pendingFrames == kBlockSize) {
                processBlock();
                pendingFrames = 0;
                outputRead = 0;
                outputReady = true;
            }
        }
    }
};

std::vector<float> copyArray(JNIEnv* env, jfloatArray array) {
    if (array == nullptr) return {};
    const jsize size = env->GetArrayLength(array);
    if (size <= 0 || size > kMaximumTaps) return {};
    std::vector<float> result(static_cast<size_t>(size));
    env->GetFloatArrayRegion(array, 0, size, result.data());
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
        return {};
    }
    for (float& sample : result) if (!std::isfinite(sample)) sample = 0.0f;
    return result;
}

} // namespace

extern "C" JNIEXPORT jlong JNICALL
Java_com_music_bitchord_playback_ConvolutionEqAudioProcessor_nativeCreate(
    JNIEnv* env,
    jobject,
    jfloatArray leftArray,
    jfloatArray rightArray,
    jint impulseRate,
    jint outputRate,
    jint channels) {
    if (impulseRate < 8000 || impulseRate > 192000 || outputRate < 8000 || outputRate > 192000 ||
        channels < 1 || channels > 2) return 0;
    auto left = resample(copyArray(env, leftArray), impulseRate, outputRate);
    auto right = resample(copyArray(env, rightArray), impulseRate, outputRate);
    if (left.empty() || right.empty()) return 0;
    auto state = std::make_unique<Convolver>();
    if (!state->configure(left, right, channels)) return 0;
    return reinterpret_cast<jlong>(state.release());
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_music_bitchord_playback_ConvolutionEqAudioProcessor_nativeProcess(
    JNIEnv* env,
    jobject,
    jlong handle,
    jfloatArray sampleArray,
    jint sampleCount,
    jint channels) {
    auto* state = reinterpret_cast<Convolver*>(handle);
    if (state == nullptr || sampleArray == nullptr || sampleCount < 0 ||
        sampleCount > env->GetArrayLength(sampleArray) || channels != state->channels) return JNI_FALSE;
    jfloat* samples = env->GetFloatArrayElements(sampleArray, nullptr);
    if (samples == nullptr) return JNI_FALSE;
    state->process(samples, sampleCount, channels);
    env->ReleaseFloatArrayElements(sampleArray, samples, 0);
    return JNI_TRUE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_music_bitchord_playback_ConvolutionEqAudioProcessor_nativeReset(JNIEnv*, jobject, jlong handle) {
    auto* state = reinterpret_cast<Convolver*>(handle);
    if (state != nullptr) state->reset();
}

extern "C" JNIEXPORT void JNICALL
Java_com_music_bitchord_playback_ConvolutionEqAudioProcessor_nativeDestroy(JNIEnv*, jobject, jlong handle) {
    delete reinterpret_cast<Convolver*>(handle);
}
