#version 100
// Gemaakt door DiMattie123, (c) 2026
// SPDX-License-Identifier: GPL-3.0-or-later AND MIT
// Noorderlicht. tex0 = landschap zonder licht, tex1 = R lucht, G sterren, B water, tex2 = kaart van de gordijnen, tex3 = spiegelbron
// u_t: seconden, loopt rond op 3600 zonder sprong. Beeld wordt gecentreerd bijgesneden tot 16:9.
precision highp float;
uniform vec2 u_res;
uniform float u_t;
uniform sampler2D u_tex0, u_tex1, u_tex2, u_tex3;
const float R = 6.2831853 / 3600.0;           // n * R * t = n volle golven per uur
vec2 beeld() {
  vec2 p = vec2(gl_FragCoord.x, u_res.y - gl_FragCoord.y);
  float s = max(u_res.x / 16.0, u_res.y / 9.0) * 9.0;
  return (p - 0.5 * u_res) / s + vec2(0.8888889, 0.5);
}
vec3 lin(vec3 c) { return pow(c, vec3(2.2)); }
float golf(float n, float fase) { return sin(fase + n * R * u_t); }
// Noise function after 'Hash without Sine', Copyright (c) 2014 David Hoskins, MIT License, see licenties/mit.txt
void uit(vec3 c) {                             // naar scherm, met ruis tegen kleurbanden
  vec2 g = fract(gl_FragCoord.xy * vec2(0.1031, 0.1030)); 
  float a = dot(g, g.yx + 33.33); g += a; float n = fract((g.x + g.y) * g.x * 7.13 + a);
  gl_FragColor = vec4(pow(clamp(c, 0.0, 1.0), vec3(0.4545455)) + (n - 0.5) / 255.0, 1.0);
}
const float HOR = 0.455;
// Rustige rimpels op het water; geeft de plek boven de horizon die in p weerspiegelt.
vec2 spiegel(vec2 p, float hor) {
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
  return vec2(p.x + z * 0.0040, clamp(2.0 * hor - p.y - abs(r) * 0.0200 * smoothstep(0.0, 0.12, w), 0.0, hor - 0.001));
}

// Een gordijn: een lijn die traag golft, met stralen die er langs schuiven. rij = rij in tex2, y = a + b*x.
vec3 gordijn(vec2 p, float rij, float a, float b, vec3 kies, float k) {
  float T = R * u_t;
  float dx = 0.030 * sin(p.x * 2.3 + 57.0 * T + k) + 0.018 * sin(p.x * 5.1 - 83.0 * T + 2.0 * k) - 0.030 * sin(p.x * 2.3 + k) - 0.018 * sin(p.x * 5.1 + 2.0 * k);
  float x = p.x + dx;
  vec3 g = texture2D(u_tex2, vec2(x * 0.5625, rij)).rgb;
  float s1 = dot(texture2D(u_tex2, vec2(x * 0.5625 + 0.020 * sin(71.0 * T + k) - 0.020 * sin(k), 0.0921)).rgb, kies);
  float s2 = dot(texture2D(u_tex2, vec2(x * 0.5625 - 0.028 * sin(47.0 * T + 1.7 * k) + 0.028 * sin(1.7 * k), 0.0921)).rgb, kies);
  float straal = max(0.06, 2.0 * mix(s1, s2, 0.5 + 0.35 * sin(p.x * 7.0 + 103.0 * T + k)));
  float y = a + b * x + (g.r - 0.5) * 0.3 + 0.010 * (sin(p.x * 4.0 + 91.0 * T + k) - sin(p.x * 4.0 + k));
  float adem = 1.0 + 0.38 * (sin(p.x * 3.1 - 119.0 * T + 1.3 * k) - sin(p.x * 3.1 + 1.3 * k)) * 0.6;
  float u = (y - p.y) / max(g.b * 0.4, 0.02);
  float e = step(0.0, u) * exp(-1.5 * max(u, 0.0)) * smoothstep(-0.02, 0.12, u), t = clamp(u / 1.9, 0.0, 1.0);
  return 0.9 * g.g * g.g * straal * max(adem, 0.15) * e * (vec3(0.05819, 0.77423, 0.32973) * (1.0 - t) * (1.0 - t) + vec3(0.02422, 0.43134, 0.32973) * 2.0 * t * (1.0 - t) + vec3(0.19752, 0.07593, 0.53564) * 2.2 * t);
}
void main() {
  vec2 p = beeld(), s = vec2(0.5625, 1.0);
  vec3 m = texture2D(u_tex1, p * s).rgb, c;
  float f = 1.0, lucht = m.r, ster = m.g * m.g;
  if (m.b > 0.5) {
    p = spiegel(p, HOR); 
    lucht = texture2D(u_tex1, p * s).r; ster = 0.0;
    c = lin(texture2D(u_tex3, vec2(p.x * 0.5625, p.y / 0.4555556)).rgb);
    f = -1.0;
  } else c = lin(texture2D(u_tex0, p * s).rgb);
  if (lucht > 0.0) {
    vec3 g = vec3(0.0), basis = c; c = vec3(0.0);
    c += gordijn(p, 0.0132, 0.4286, -0.1143, vec3(1.0, 0.0, 0.0), 0.40);
    c += gordijn(p, 0.0395, 0.3825, -0.1500, vec3(0.0, 1.0, 0.0), 2.10);
    c += gordijn(p, 0.0658, 0.4131, -0.0692, vec3(0.0, 0.0, 1.0), 4.00);
    g = lin(texture2D(u_tex2, vec2((p.x * 270.0 + 0.5) / 2048.0, (34.0 + p.y * 268.0) / 304.0)).rgb) * 0.1 * (1.0 + 0.10 * sin(p.x * 2.0 + 67.0 * R * u_t) - 0.10 * sin(p.x * 2.0));
    c = c * 0.85 + g * 0.75;
    float top = max(c.r, max(c.g, c.b)) ;
    c /= 1.0 + 0.55 * top; top = max(c.r, max(c.g, c.b));
    c = basis + lucht * c + vec3(ster) * (1.0 - clamp(top * 1.6, 0.0, 0.8));
  }
  if (f < 0.0) {
    float y = beeld().y; f = 0.42 + 0.58 * exp(-(y - HOR) / 0.22);
    c = c * f * 0.92 + vec3(0.00011, 0.00226, 0.00658) * (1.0 - f);
  }
  uit(c);
}
