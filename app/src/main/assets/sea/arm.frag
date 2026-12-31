in vec2 vUV; in vec3 vN, vP; in float vId;
out vec4 o;
void main() {
  vec3 V = normalize(eye() - vP); float nv = min(abs(dot(normalize(vN + 1e-5), V)), 1.), fres = pow(1. - nv, 1.6);
  float s = vUV.y, e = abs(vUV.x), where = (uPulse.x - .75) * 1.2, pulse = exp(-sq((s - where) * 4.)) * uPulse.y;
  float edge = smoothstep(.80, .95, e) * smoothstep(1.0, .96, e), silk = .72 + .28 * sin(vUV.x * 15. + 4. * noise(vec2(s * 9. + vId * 7., vUV.x * 2.)));
  vec3 c = mix(uHeart, uBody, .35 + .5 * s) * (.040 + .20 * fres) * silk + uRim * edge * (.09 + .45 * pulse) + uHeart * pulse * .10 * silk;
  float fade = smoothstep(.0, .22, s) * smoothstep(1., .6, s) * smoothstep(1., .90, e);
  o = clean(vec4(c * fade, (.07 + .13 * fres) * fade) * uShow);
}
