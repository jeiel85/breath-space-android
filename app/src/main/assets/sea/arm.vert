layout(location = 0) in vec3 aAt;   // 몇째 팔, 길이의 자리, 너비의 자리(-1~1)
out vec2 vUV; out vec3 vN, vP; out float vId;
vec3 at(float id, float s, float x) {
  float u = (id + .5) / uPulse.w * TAU + .4, len = uArm.x * mix(.8, 1.1, hash(id + 11.));
  vec2 now = past(0., 0.), then = past(s * 2.3, 0.);
  float R = mix(uBell.y, uBell.x, then.x), H = mix(uBell.w, uBell.z, now.x);
  float out1 = (.05 + uArm.w * smoothstep(0., .5, s) * (1. - .5 * s)) * R;
  vec3 c = vec3(cos(u) * out1, H * .42 - s * len + (then.y - now.y) * 1.2 * s, sin(u) * out1) + sway(s, id * 3.1, uTent.z * .7);
  float turnBy = u + s * 3.2 + .5 * sin(s * 4. - uTime * .4 + id), w = uArm.y * (.25 + 1.25 * smoothstep(0., .22, s)) * pow(max(1. - s, 0.), .55);
  vec3 side = vec3(cos(turnBy), 0., sin(turnBy)), face = vec3(-side.z, 0., side.x);
  float e = abs(x), fr = uArm.z * smoothstep(.15, 1., e) * w * .62;
  float a = s * 30. * (1. + .25 * sin(id * 2.4)) + id * 2. - uTime * .55 + x * 1.2, b = s * 67. + id * 5. + uTime * .4 - x;
  c += side * (x * w * (.82 + .18 * sin(s * 17. + id)) + sign(x) * fr * .45 * cos(a)) + face * fr * (sin(a) + .34 * sin(b));
  c.y += fr * .55 * cos(a + 1.1) + fr * .2 * cos(b);
  return lean(c, now.y);
}
void main() {
  float id = aAt.x, s = aAt.y, x = aAt.z; vec3 p = at(id, s, x), a = at(id, s + .006, x), b = at(id, s, x + .08);
  vN = normalize(cross(a - p, b - p) + 1e-5); vP = p; vUV = vec2(x, s); vId = id; gl_Position = project(p);
}
