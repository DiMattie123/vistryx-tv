#version 100
// Made by DiMattie123, (c) 2026
// SPDX-License-Identifier: GPL-3.0-or-later AND MIT
// Mountain lake. tex0 = image without clouds, tex1 = mirror source, tex2 = R water, G sky, tex3 = two cloud layers
// u_t: seconds, wraps at 3600 without a jump. The image is cropped to 16:9 around its centre.
precision highp float;
uniform vec2 u_res;
uniform float u_t;
uniform sampler2D u_tex0, u_tex1, u_tex2, u_tex3;
const float R = 6.2831853 / 3600.0;           // n * R * t = n full waves per hour
vec2 picture() {
  vec2 p = vec2(gl_FragCoord.x, u_res.y - gl_FragCoord.y);
  float s = max(u_res.x / 16.0, u_res.y / 9.0) * 9.0;
  return (p - 0.5 * u_res) / s + vec2(0.8888889, 0.5);
}
vec3 lin(vec3 c) { return pow(c, vec3(2.2)); }
float wave(float n, float phase) { return sin(phase + n * R * u_t); }
// Noise function after 'Hash without Sine', Copyright (c) 2014 David Hoskins, MIT License, see licenses/mit.txt
void finish(vec3 c) {                             // to the screen, with noise against colour bands
  vec2 g = fract(gl_FragCoord.xy * vec2(0.1031, 0.1030)); 
  float a = dot(g, g.yx + 33.33); g += a; float n = fract((g.x + g.y) * g.x * 7.13 + a);
  gl_FragColor = vec4(pow(clamp(c, 0.0, 1.0), vec3(0.4545455)) + (n - 0.5) / 255.0, 1.0);
}
const float HOR = 0.45;
// Gentle ripples on the water; returns the spot above the horizon that is reflected in p.
vec2 mirror(vec2 p, float hor) {
  float w = max(p.y - hor, 0.0005), d = 0.10 / w, T = R * u_t, a, r = 0.0, z = 0.0;
  vec2 q = vec2((p.x - 0.89) * d, d);
  float e = d * d * 0.0074074; e *= e;
  float sa = sin(q.x * 3.0), ca = cos(q.x * 3.0);
  a = exp(-e * 25.000) * 0.6983 * cos(dot(q, vec2(-2.2411, 13.2631)) + 3.2127 + 1.0000 * sa + 0.0000 * ca + 240.0 * T); r += a; z += a * -0.8292;
  a = exp(-e * 44.556) * 0.6311 * cos(dot(q, vec2(6.9077, 12.5877)) + 0.5079 + -0.2824 * sa + 0.9593 * ca + 277.0 * T); r += a; z += a * 0.6020;
  a = exp(-e * 79.408) * 0.5704 * cos(dot(q, vec2(-9.1274, 17.0095)) + 2.3655 + -0.8404 * sa + -0.5419 * ca + 320.0 * T); r += a; z += a * -0.6284;
  a = exp(-e * 141.523) * 0.5155 * cos(dot(q, vec2(-5.1082, 31.7044)) + 1.0966 + 0.7572 * sa + -0.6532 * ca + 370.0 * T); r += a; z += a * -0.8047;
  a = exp(-e * 252.226) * 0.4660 * cos(dot(q, vec2(-16.0132, 30.8507)) + 3.4176 + 0.4127 * sa + 0.9109 * ca + 428.0 * T); r += a; z += a * -0.6664;
  a = exp(-e * 449.524) * 0.4211 * cos(dot(q, vec2(3.4853, 58.9549)) + 2.9980 + -0.9903 * sa + 0.1386 * ca + 494.0 * T); r += a; z += a * 0.3458;
  a = exp(-e * 801.153) * 0.3806 * cos(dot(q, vec2(6.2476, 78.2618)) + 4.9570 + 0.1468 * sa + -0.9892 * ca + 571.0 * T); r += a; z += a * 0.4573;
  a = exp(-e * 1427.834) * 0.3440 * cos(dot(q, vec2(-35.9262, 77.6624)) + 2.3230 + 0.9074 * sa + 0.4202 * ca + 660.0 * T); r += a; z += a * -0.7845;
  a = exp(-e * 2544.722) * 0.3109 * cos(dot(q, vec2(-57.7657, 81.2595)) + 5.8371 + -0.6594 * sa + 0.7518 * ca + 762.0 * T); r += a; z += a * -0.2649;
  a = exp(-e * 4535.266) * 0.2810 * cos(dot(q, vec2(-15.4816, 186.0048)) + 3.8254 + -0.5350 * sa + -0.8449 * ca + 881.0 * T); r += a; z += a * -0.4749;
  a = exp(-e * 8082.865) * 0.2540 * cos(dot(q, vec2(-40.5650, 238.3015)) + 5.9236 + 0.9616 * sa + -0.2746 * ca + 1018.0 * T); r += a; z += a * -0.8330;
  a = exp(-e * 14405.484) * 0.2296 * cos(dot(q, vec2(31.7499, 330.0102)) + 0.8381 + -0.0082 * sa + 1.0000 * ca + 1176.0 * T); r += a; z += a * 0.5399;
  a = exp(-e * 25673.814) * 0.2075 * cos(dot(q, vec2(151.4709, 330.9213)) + 3.1014 + -0.9569 * sa + -0.2903 * ca + 1359.0 * T); r += a; z += a * 0.7942;
  a = exp(-e * 45756.513) * 0.1875 * cos(dot(q, vec2(-0.4613, 598.9409)) + 6.0228 + 0.5488 * sa + -0.8360 * ca + 1570.0 * T); r += a; z += a * -0.0046;
  return vec2(p.x + z * 0.0032, clamp(2.0 * hor - p.y - abs(r) * 0.0160 * smoothstep(0.0, 0.12, w), 0.0, hor - 0.001));
}
// Clouds: two layers that drift at their own pace, so the shape changes slowly. c = linear colour.
vec3 cloud(vec3 c, vec2 p, float sky, float light) {
  float u = p.x * 0.28125, v = min(p.y / 0.48, 0.998), t = u_t / 3600.0;
  float a = texture2D(u_tex3, vec2((fract(u - 9.0 * t) * 2047.0 + 0.5) / 2048.0, v)).r;
  float b = texture2D(u_tex3, vec2((fract(u - 6.0 * t) * 2047.0 + 0.5) / 2048.0, v)).g;
  float d = smoothstep(0.02, 0.55, (a * 2.0 - 1.0) + 0.6 * (b * 2.0 - 1.0)) * (1.0 - smoothstep(0.30, 0.46, p.y)) * 0.55 * sky;
  vec2 g = (p - vec2(0.80, 0.40)) / vec2(0.75, 0.20);
  return mix(c, (vec3(0.69408, 0.32973, 0.28445) * 0.50 + exp(-dot(g, g)) * 0.35 * vec3(1.00000, 0.46474, 0.26736)) * light, d);
}
void main() {
  vec2 p = picture(), s = vec2(0.5625, 1.0);
  vec3 c = lin(texture2D(u_tex0, p * s).rgb);
  vec2 m = texture2D(u_tex2, p * s).rg;
  float side = 0.80 * (1.0 - 0.30 * (1.0 - smoothstep(0.0, 0.9, p.x)));
  if (m.x < 1.0) c = cloud(c, p, m.y, side);
  if (m.x > 0.0) {
    vec2 q = mirror(p, HOR);
    float f = 0.42 + 0.58 * exp(-(p.y - HOR) / 0.22);
    vec3 w = lin(texture2D(u_tex1, vec2(q.x * 0.5625, q.y / 0.45)).rgb);
    w = cloud(w, q, texture2D(u_tex2, q * s).g, 1.0) * f * 0.92 + vec3(0.00120, 0.00658, 0.01699) * (1.0 - f);
    c = mix(c, w * side * (1.0 - 0.45 * smoothstep(0.5, 1.0, p.y)), m.x);
  }
  finish(c);
}
