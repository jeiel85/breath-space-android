in vec2 vUV; in float vFar, vThin, vId; flat in int vWho;
out vec4 o;
void main() {
  vec3 body = uBody, rim = uRim; if (uCrowd > 0) { body = uHue[vWho].rgb; rim = mix(body, vec3(1), .35); }
  float s = vUV.y, x = vUV.x, soft = exp(-x * x * 5.) ;
  float bead = pow(max(.5 + .5 * sin(s * 150. + vId * 5.), 0.), 6.);
  float where = uPulse.x - 1., pulse = uCrowd > 0 ? 0. : exp(-sq((s - where) * 4.6)) * uPulse.y * step(-.4, where);
  vec3 c = mix(rim, body, s * .7) * (.16 + .26 * bead) * (1. - s * .55) + rim * pulse * (.9 + 1.2 * bead);
  float fade = smoothstep(0., .02, s) * smoothstep(1., .55, s) * soft * vThin;
  float fog = exp(-max(vFar, 0.) * uSea.z);
  o = clean(vec4(c * fade * fog, .12 * fade * fog) * (uCrowd > 0 ? 1. : uShow));
}
