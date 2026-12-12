#ifndef AFTERBETO_MOTIONLAB_H
#define AFTERBETO_MOTIONLAB_H

#include <vector>

enum class EasingType {
    LINEAR = 0,
    EASE_IN = 1,
    EASE_OUT = 2,
    EASE_IN_OUT = 3
};

struct Keyframe {
    long timeMs;
    float value;
    EasingType easing;
};

class MotionLab {
public:
    static float interpolate(const std::vector<Keyframe>& keyframes, long currentTimeMs);
    static float applyEasing(float t, EasingType type);
};

#endif
