#include "MotionLab.h"
#include <algorithm>

float MotionLab::applyEasing(float t, EasingType type) {
    if (t < 0.0f) t = 0.0f;
    if (t > 1.0f) t = 1.0f;

    switch (type) {
        case EasingType::EASE_IN:
            return t * t;
        case EasingType::EASE_OUT:
            return t * (2.0f - t);
        case EasingType::EASE_IN_OUT:
            return t < 0.5f ? 2.0f * t * t : -1.0f + (4.0f - 2.0f * t) * t;
        case EasingType::LINEAR:
        default:
            return t;
    }
}

float MotionLab::interpolate(const std::vector<Keyframe>& keyframes, long currentTimeMs) {
    if (keyframes.empty()) return 0.0f;
    if (currentTimeMs <= keyframes.front().timeMs) return keyframes.front().value;
    if (currentTimeMs >= keyframes.back().timeMs) return keyframes.back().value;

    for (size_t i = 0; i < keyframes.size() - 1; ++i) {
        const auto& k1 = keyframes[i];
        const auto& k2 = keyframes[i + 1];

        if (currentTimeMs >= k1.timeMs && currentTimeMs <= k2.timeMs) {
            float duration = static_cast<float>(k2.timeMs - k1.timeMs);
            if (duration <= 0.0f) return k1.value;

            float progress = static_cast<float>(currentTimeMs - k1.timeMs) / duration;
            float eased = applyEasing(progress, k1.easing);
            return k1.value + (k2.value - k1.value) * eased;
        }
    }
    return keyframes.back().value;
}
