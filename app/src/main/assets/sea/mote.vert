out float vGlow; out float vSize;
uniform float uFall;
void main() {
  float n = float(gl_VertexID); vec3 h = vec3(hash(n), hash(n + 91.), hash(n + 173.)); float deep = mix(-9., 4.6, h.z * h.z);
  float span = 7. + (4.6 - deep) * .9, y = mod(h.y * span + uTime * -.035 * (.4 + h.x) + uFall * .5, span) - span * .5;
  vec3 p = vec3((h.x - .5) * span * 1.4 + .25 * sin(uTime * .17 + n), y + uCam.w, deep + .2 * cos(uTime * .13 + n * 2.));
  vec4 c = project(p); float near = 1. / max(c.w, .4), out1 = abs(c.w - uCam.z) / uCam.z;
  float s = (.010 + .012 * hash(n + 5.)) * uProj.y * near * uRes.y * .5; vSize = s * (1. + out1 * 2.2) + 1.2;
  vGlow = (.10 + .55 * pow(hash(n + 31.), 6.) * (1. + uSea.w * 3. * (.5 + .5 * sin(uTime * (.4 + h.x) + n)))) / (1. + out1 * out1 * 9.) * smoothstep(.3, 1.5, c.w);
  gl_PointSize = min(vSize * 2., 90.); gl_Position = c;
}
