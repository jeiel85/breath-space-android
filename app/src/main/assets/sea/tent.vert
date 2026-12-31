layout(location = 0) in vec3 aAt;   // 몇째 촉수, 길이의 자리, 옆
out vec2 vUV; out float vFar, vThin, vId; flat out int vWho;
vec3 at(float id, float s, float seed) {
  float n = uPulse.z, u = (id + .5) / n * TAU + .12 * (hash(id) - .5), len = uTent.x * mix(.62, 1.12, hash(id + 7.));
  vec3 m = bellAt(u, 1., seed); float lag = s * 2.9;
  vec2 then = past(lag, seed), now = past(0., seed);
  float r0 = length(m.xz), rr = mix(uBell.y, uBell.x, then.x) / mix(uBell.y, uBell.x, now.x);
  float pull = mix(1., rr, smoothstep(0., .35, s)) * mix(1., uTent.w, smoothstep(0., 1., s));
  vec3 p = vec3(m.x * pull, m.y - s * len * mix(1.08, .90, now.x) + (then.y - now.y) * 1.3 * s, m.z * pull);
  return lean(p + sway(s, id, uTent.z), now.y);
}
void main() {
  int who = gl_InstanceID; float seed = uCrowd > 0 ? uHue[who].w : 0., id = aAt.x, s = aAt.y;
  vec3 p = at(id, s, seed), q = at(id, s + .02, seed);
  float k = 1.; if (uCrowd > 0) { k = uMate[who].w; p = p * k + uMate[who].xyz; q = q * k + uMate[who].xyz; }
  vec4 a = project(p), b = project(q);
  vec2 dir = (b.xy / b.w - a.xy / a.w) * uRes; dir = length(dir) > 1e-4 ? normalize(dir) : vec2(0, 1);
  float px = uTent.y * k * uProj.y / a.w * uRes.y * .5 * mix(1., .35, s) * mix(.7, 1.3, hash(id + 3.)), wide = max(px, 1.1);
  a.xy += vec2(-dir.y, dir.x) * aAt.z * wide * 2.2 / uRes * a.w;
  vUV = vec2(aAt.z, s); vThin = clamp(px / wide, .15, 1.); vId = id; vFar = uCrowd > 0 ? a.w - uCam.z : 0.; vWho = who; gl_Position = a;
}
