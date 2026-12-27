#version 100
// Blauwe planeet, met NASA Blue Marble. tex0 = lucht en halo, tex1 = aarde (3 stroken van 120 graden onder elkaar), tex2 = wolken (2 stroken), tex3 = stadslichten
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
void uit(vec3 c) {                             // naar scherm, met ruis tegen kleurbanden
  vec2 g = fract(gl_FragCoord.xy * vec2(0.1031, 0.1030)); 
  float a = dot(g, g.yx + 33.33); g += a; float n = fract((g.x + g.y) * g.x * 7.13 + a);
  gl_FragColor = vec4(pow(clamp(c, 0.0, 1.0), vec3(0.4545455)) + (n - 0.5) / 255.0, 1.0);
}

const float SNEL = 3.0, WOLK = 4.0;            // omwentelingen per uur
const float START = 0.525;                     // lengtegraad vooraan op u_t = 0 (0.5 = Greenwich)
vec3 aarde(float u, float v) {
  u = fract(u) * 3.0; float h = floor(u);
  return texture2D(u_tex1, vec2(((u - h) * 2047.0 + 0.5) / 2048.0, (clamp(v, 0.001, 0.999) + h) * 1365.0 / 4096.0)).rgb;
}
float wolken(float u, float v) {
  u = fract(u) * 2.0; float h = floor(u);
  return smoothstep(0.06, 0.85, texture2D(u_tex2, vec2(((u - h) * 2047.0 + 0.5) / 2048.0, (clamp(v, 0.001, 0.999) + h) * 0.5)).r);
}
vec2 plek(vec2 q) {                            // punt op de schijf -> (lengte, breedte) als deel van de kaart
  vec3 P = vec3(q.x, -q.y, sqrt(max(1.0 - dot(q, q), 0.0)));
  float n = dot(P, vec3(-0.15302, 0.96610, -0.20791)), o = dot(P, vec3(0.98769, 0.15643, 0.0)), d = dot(P, vec3(-0.03252, 0.20535, 0.97815));
  return vec2(atan(o, d) / 6.2831853 + START, (78.5 - degrees(asin(clamp(n, -1.0, 1.0)))) / 70.0);
}
void main() {
  vec2 p = beeld(), q = (p - vec2(1.18, 1.50)) / 1.20;
  vec3 c = lin(texture2D(u_tex0, p * vec2(0.5625, 1.0)).rgb);
  float r2 = dot(q, q), r = sqrt(r2);
  if (r < 1.0008) {
    const vec3 L = vec3(0.66288, -0.74842, 0.02138);
    float z = sqrt(max(1.0 - r2, 0.0)), lam = q.x * L.x + q.y * L.y + z * L.z, t = u_t / 3600.0;
    vec2 g = plek(q), k = plek(q * (1.0 - 0.0005));   // twee punten: rustig beeld aan de rand
    vec3 a = 0.5 * (lin(aarde(g.x - t * SNEL, g.y)) + lin(aarde(k.x - t * SNEL, k.y)));
    float zee = clamp((a.b - a.r) * 9.0, 0.0, 1.0) * (1.0 - smoothstep(0.10, 0.30, a.g));
    float grijs = dot(a, vec3(0.30, 0.59, 0.11));  // zand en ondiep water temperen, zodat witte tekst leesbaar blijft
    a = mix(vec3(grijs), a, 0.80) * 1.15 / (1.0 + 1.3 * grijs) + zee * vec3(0.0015, 0.0100, 0.0260);
    float w = wolken(g.x - t * WOLK, g.y), sch = wolken(g.x - t * WOLK - 0.0012, g.y - 0.006);
    float glans = max(dot(vec3(q, z), vec3(0.46270, -0.52240, 0.71630)), 0.0); glans *= glans; glans *= glans; glans *= glans; glans *= glans;
    vec3 o = a * (1.0 - 0.50 * sch) + zee * glans * vec3(0.10, 0.12, 0.13);
    o = mix(o, vec3(0.72, 0.76, 0.80), w * 0.93);
    float dag = smoothstep(-0.05, 0.55, lam), s = (lam - 0.04) / 0.07;
    o *= dag * 1.05 + exp(-s * s) * 0.10 * vec3(1.00000, 0.32973, 0.11658);
    vec3 stad = lin(texture2D(u_tex3, vec2((fract(g.x - t * SNEL) * 2047.0 + 0.5) / 2048.0, clamp(g.y, 0.002, 0.998))).rrr);
    o += stad * vec3(1.0, 0.62, 0.28) * 0.9 * (1.0 - smoothstep(-0.10, 0.12, lam)) * (1.0 - 0.8 * w) + 0.5 * vec3(0.00018, 0.00080, 0.00370);
    float f = 1.0 - z; f = clamp(f * f * f * 0.80, 0.0, 1.0);
    o = mix(o, vec3(0.16044, 0.44232, 1.00000) * min(dag * 1.1, 1.0), f);
    o *= 1.0 - 0.58 * smoothstep(0.45, 1.0, p.y);
    c = mix(o, c, smoothstep(0.9992, 1.0008, r));
  }
  uit(c);
}
