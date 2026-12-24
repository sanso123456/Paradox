#version 150

uniform sampler2D DiffuseSampler;
uniform vec2 OutSize;
uniform float Invert;

in vec2 texCoord;
out vec4 fragColor;

float luma(vec2 uv) {
    return dot(texture(DiffuseSampler, clamp(uv, 0.0, 1.0)).rgb, vec3(0.299, 0.587, 0.114));
}

void main() {
    float l = luma(texCoord);
    float v;
    if (l < 0.002) {
        v = 0.0;
    } else if (l > 0.998) {
        v = 1.0;
    } else {
        vec2 s = 1.6 * max(1.0, OutSize.y / 720.0) / OutSize;
        l = (2.0 * l + luma(texCoord + s) + luma(texCoord - s) + luma(texCoord + vec2(s.x, -s.y)) + luma(texCoord + vec2(-s.x, s.y))) / 6.0;
        vec2 r = vec2(OutSize.y * 0.055) / OutSize;
        float near = 0.0;
        for (int i = 0; i < 8; i++) {
            float a = 0.785398 * float(i) + 0.39;
            near += luma(texCoord + vec2(cos(a), sin(a)) * r * (i % 2 == 0 ? 1.0 : 0.5));
        }
        near /= 8.0;
        v = step(mix(0.40, near, 0.62), l);
        vec2 e = max(1.0, OutSize.y / 720.0) / OutSize;
        float gx = luma(texCoord + vec2(e.x, 0.0)) - luma(texCoord - vec2(e.x, 0.0));
        float gy = luma(texCoord + vec2(0.0, e.y)) - luma(texCoord - vec2(0.0, e.y));
        if (abs(gx) + abs(gy) > 0.20) v = 0.0;
    }
    fragColor = vec4(vec3(Invert > 0.5 ? 1.0 - v : v), 1.0);
}
