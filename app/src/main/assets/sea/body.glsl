// 몸의 모양. 갓과 촉수와 입팔이 함께 쓴다.
mat3 turn() { float a = uCam.x, b = uCam.y; float ca = cos(a), sa = sin(a), cb = cos(b), sb = sin(b); return mat3(ca, sa * sb, sa * cb, 0., cb, -sb, -sa, ca * sb, ca * cb); }
vec4 project(vec3 p) { vec3 q = turn() * (p - vec3(0, uCam.w, 0)); float z = uCam.z - q.z; return vec4(q.x * uProj.x, q.y * uProj.y, z * .02, z); }
vec3 eye() { return transpose(turn()) * vec3(0, 0, uCam.z) + vec3(0, uCam.w, 0); }
vec2 past(float lag, float seed) {
  if (uCrowd > 0) { float t = uTime * .8 + seed * TAU - lag * 1.1; float o = .5 + .5 * sin(t); return vec2(o * o * (3. - 2. * o), .22 * cos(t)); }
  float i = clamp(lag / .12, 0., 31.99); int k = int(i); return mix(uHist[k], uHist[k + 1], fract(i));
}
float square(float u) { float n = uForm.y; return n < 2.05 ? 1. : pow(pow(abs(cos(u)), n) + pow(abs(sin(u)), n), -1. / n); }
vec3 bellAt(float u, float v, float seed) {
  float b = past(v * .42, seed).x, quick = past(0., seed).x - past(.5, seed).x;
  float R = mix(uBell.y, uBell.x, b), H = mix(uBell.w, uBell.z, b);
  float a = v * 1.5708 * mix(1.17, 1.0, b);
  float edge = smoothstep(.72, 1., v), lap = cos(u * uForm.z);
  float r = pow(max(sin(min(a, 1.5708)), 1e-5), uForm.x) * (a > 1.5708 ? cos((a - 1.5708) * .9) : 1.) * R;
  float y = cos(a) * H;
  r += edge * (-quick * .30 + .05 * b) * R; y += edge * quick * .20;
  r *= 1. + uForm.w * lap * edge * .5 + .012 * sin(u * 3. + uTime * .37 + v * 3.);
  y += uForm.w * (abs(lap) - .6) * edge * .9 + .02 * sin(u * 2. - uTime * .5) * v;
  r *= mix(1., square(u), smoothstep(0., .5, v));
  return vec3(cos(u) * r, y, sin(u) * r);
}
vec3 sway(float s, float id, float amount) {
  float t = uTime;
  return vec3(sin(s * 5.2 - t * .62 + id * 1.7) + .5 * sin(s * 11. - t * 1.05 + id * 4.1), 0., cos(s * 4.6 - t * .55 + id * 2.3) + .5 * cos(s * 9.7 - t * .93 + id * 3.3)) * amount * s;
}
vec3 lean(vec3 p, float y) { float k = .05 * sin(uTime * .23), m = .04 * cos(uTime * .19); return vec3(p.x + k * p.y, p.y + y, p.z + m * p.y); }
