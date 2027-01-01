#version 100
// Made by DiMattie123, (c) 2026
// SPDX-License-Identifier: GPL-3.0-or-later AND MIT
// Blue planet, with NASA Blue Marble. tex0 = sky and halo, tex1 = earth (3 strips of 120 degrees, one below the other), tex2 = clouds (2 strips), tex3 = city lights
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

const float EARTH = 3.0, CLOUD = 6.0, CLOUD2 = 4.0;   // turns per hour: earth, clouds, second cloud layer
const float START = 0.525;                     // longitude in front at u_t = 0 (0.5 = Greenwich)
vec3 earth(float u, float v) {
  u = fract(u) * 3.0; float h = floor(u);
  return texture2D(u_tex1, vec2(((u - h) * 2047.0 + 0.5) / 2048.0, (clamp(v, 0.001, 0.999) + h) * 1365.0 / 4096.0)).rgb;
}
float clouds(float u, float v) {
  u = fract(u) * 2.0; float h = floor(u);
  return texture2D(u_tex2, vec2(((u - h) * 2047.0 + 0.5) / 2048.0, (clamp(v, 0.001, 0.999) + h) * 0.5)).r;
}
// Swell at sea: waves on the scale of the planet, moving slowly across the ocean. Softer towards the edge (z = 0).
float swell(float u, float v, float z) {
  float T = R * u_t, a, r = 0.0;
  float k = sin(6.2831853 * (37.0 * u + 4.1 * v) - 61.0 * T) + sin(6.2831853 * (-23.0 * u + 7.3 * v) + 47.0 * T), m = sin(6.2831853 * (29.0 * u - 6.2 * v) + 53.0 * T) + sin(6.2831853 * (51.0 * u + 3.0 * v) + 71.0 * T);
  a = 1.000 * smoothstep(0.10, 0.34, z) * cos(6.2831853 * (51.0 * u + 31.947 * v) - 662.0 * T + 2.053 + 2.79 * m); r += a;
  a = 0.917 * smoothstep(0.11, 0.36, z) * cos(6.2831853 * (137.0 * u + 27.115 * v) - 764.0 * T + 2.002 + 2.59 * k); r += a;
  a = 0.836 * smoothstep(0.13, 0.38, z) * cos(6.2831853 * (28.0 * u + 63.173 * v) - 892.0 * T + 5.463 + 2.19 * m); r += a;
  a = 0.765 * smoothstep(0.16, 0.41, z) * cos(6.2831853 * (203.0 * u + 64.134 * v) - 1034.0 * T + 2.750 + 2.17 * k); r += a;
  a = 0.704 * smoothstep(0.20, 0.45, z) * cos(6.2831853 * (128.0 * u + 107.143 * v) - 1189.0 * T + 0.672 + 2.28 * m); r += a;
  a = 0.648 * smoothstep(0.24, 0.49, z) * cos(6.2831853 * (483.0 * u + 64.782 * v) - 1365.0 * T + 1.516 + 2.06 * k); r += a;
  return r * (0.70 + 0.22 * sin(6.2831853 * (17.0 * u - 3.3 * v) + 41.0 * T) + 0.22 * sin(6.2831853 * (44.0 * u + 5.9 * v) - 59.0 * T));
}
vec2 spot(vec2 q) {                            // point on the disc -> (longitude, latitude) as a fraction of the map
  vec3 P = vec3(q.x, -q.y, sqrt(max(1.0 - dot(q, q), 0.0)));
  float n = dot(P, vec3(-0.15302, 0.96610, -0.20791)), o = dot(P, vec3(0.98769, 0.15643, 0.0)), d = dot(P, vec3(-0.03252, 0.20535, 0.97815));
  return vec2(atan(o, d) / 6.2831853 + START, (78.5 - degrees(asin(clamp(n, -1.0, 1.0)))) / 70.0);
}
void main() {
  vec2 p = picture(), q = (p - vec2(1.18, 1.50)) / 1.20;
  vec3 c = lin(texture2D(u_tex0, p * vec2(0.5625, 1.0)).rgb);
  float r2 = dot(q, q), r = sqrt(r2);
  if (r < 1.0008) {
    const vec3 L = vec3(0.66288, -0.74842, 0.02138);
    float z = sqrt(max(1.0 - r2, 0.0)), lam = q.x * L.x + q.y * L.y + z * L.z, t = u_t / 3600.0;
    vec2 g = spot(q), k = spot(q * (1.0 - 0.0005));   // two points: a calm image at the edge
    vec3 a = 0.5 * (lin(earth(g.x - t * EARTH, g.y)) + lin(earth(k.x - t * EARTH, k.y)));
    float sea = clamp((a.b - a.r) * 9.0, 0.0, 1.0) * (1.0 - smoothstep(0.10, 0.30, a.g));
    float grey = dot(a, vec3(0.30, 0.59, 0.11));  // tone down sand and shallow water, so white text stays readable
    a = mix(vec3(grey), a, 0.80) * 1.15 / (1.0 + 1.3 * grey) + sea * vec3(0.0015, 0.0100, 0.0260);
    // clouds drift faster than the earth turns, meander slowly and dissolve where the second layer is thin
    vec2 b = vec2(g.x - t * CLOUD, g.y); float T = R * u_t;
    b += vec2(0.0016, 0.0085) * vec2(sin(6.2831853 * (9.0 * b.x + 2.1 * b.y) + 67.0 * T) + 0.6 * sin(6.2831853 * (-17.0 * b.x + 3.7 * b.y) - 101.0 * T), sin(6.2831853 * (13.0 * b.x - 1.3 * b.y) - 79.0 * T) + 0.6 * sin(6.2831853 * (21.0 * b.x + 2.9 * b.y) + 113.0 * T));
    float thin = 0.05 - 0.30 * clouds(g.x - t * CLOUD2 + 0.37, 1.0 - g.y);
    float w = smoothstep(max(0.05, 0.06 + thin), 0.85 + thin, clouds(b.x, b.y)), shade = smoothstep(max(0.05, 0.06 + thin), 0.85 + thin, clouds(b.x - 0.0012, b.y - 0.006));
    if (sea > 0.01) {
      float d = swell(g.x - t * EARTH, g.y, z), spark = smoothstep(0.7, 2.6, d);
      a *= 1.0 + sea * 0.26 * clamp(d, -2.0, 2.5);
      a += sea * spark * vec3(0.018, 0.046, 0.080);
    }
    float shine = max(dot(vec3(q, z), vec3(0.46270, -0.52240, 0.71630)), 0.0); shine *= shine; shine *= shine; shine *= shine; shine *= shine;
    vec3 o = a * (1.0 - 0.50 * shade) + sea * shine * vec3(0.10, 0.12, 0.13);
    o = mix(o, vec3(0.72, 0.76, 0.80), w * 0.93);
    float day = smoothstep(-0.05, 0.55, lam), s = (lam - 0.04) / 0.07;
    o *= day * 1.05 + exp(-s * s) * 0.10 * vec3(1.00000, 0.32973, 0.11658);
    vec3 city = lin(texture2D(u_tex3, vec2((fract(g.x - t * EARTH) * 2047.0 + 0.5) / 2048.0, clamp(g.y, 0.002, 0.998))).rrr);
    o += city * vec3(1.0, 0.62, 0.28) * 0.9 * (1.0 - smoothstep(-0.10, 0.12, lam)) * (1.0 - 0.8 * w) + 0.5 * vec3(0.00018, 0.00080, 0.00370);
    float f = 1.0 - z; f = clamp(f * f * f * 0.80, 0.0, 1.0);
    o = mix(o, vec3(0.16044, 0.44232, 1.00000) * min(day * 1.1, 1.0), f);
    o *= 1.0 - 0.58 * smoothstep(0.45, 1.0, p.y);
    c = mix(o, c, smoothstep(0.9992, 1.0008, r));
  }
  finish(c);
}
