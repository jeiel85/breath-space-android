layout(location = 0) in vec3 aAt;
uniform float uInner;
out vec3 vN, vP; out vec2 vUV; out float vFar; flat out int vWho;
void main() {
  int who = gl_InstanceID; float seed = uCrowd > 0 ? uHue[who].w : 0.; float u = aAt.x * TAU, v = max(aAt.y, .004);
  vec3 p = bellAt(u, v, seed), a = bellAt(u + .03, v, seed), b = bellAt(u, v + .012, seed);
  vec3 n = normalize(cross(a - p, b - p) + vec3(0, 1e-7, 0)); if (dot(n, vec3(p.x, p.y + .2, p.z)) < 0.) n = -n;
  p -= n * uInner * mix(.10, .02, v); p.y -= uInner * .05 * (1. - v);
  vec3 q = lean(p, past(0., seed).y);
  if (uCrowd > 0) q = q * uMate[who].w + uMate[who].xyz;
  vN = n; vP = q; vUV = vec2(u, v); vec4 c = project(q); vFar = uCrowd > 0 ? c.w - uCam.z : 0.; vWho = who; gl_Position = c;
}
