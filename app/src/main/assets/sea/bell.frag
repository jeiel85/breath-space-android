in vec3 vN, vP; in vec2 vUV; in float vFar; flat in int vWho;
uniform float uInner;
out vec4 o;
float lines(float u, float n, float w) { float f = abs(fract(u / TAU * n) - .5) * 2.; return smoothstep(w, w * .15, f); }
void main() {
  vec3 body = uBody, rim = uRim, heart = uHeart; float seed = 0.;
  if (uCrowd > 0) { body = uHue[vWho].rgb; rim = mix(body, vec3(1), .35); heart = rim; seed = uHue[vWho].w; }
  vec3 V = normalize(eye() - vP), N = normalize(vN + vec3(0, 1e-5, 0)); float side = dot(N, V), nv = min(abs(side), 1.);
  float u = vUV.x, v = vUV.y, open = past(0., seed).x;
  float fres = pow(1. - nv, 2.4) * smoothstep(0., .10, nv);
  float up = .5 + .5 * N.y;
  // 갓을 지나는 관: 바깥으로 갈수록 둘, 넷으로 갈라진다.
  float wide = .07 / max(v, .12);
  float canal = lines(u, 16., wide * .55) * smoothstep(.40, .55, v);
  canal = max(canal, lines(u + TAU / 64., 32., wide * .85) * smoothstep(.62, .74, v) * .8);
  canal = max(canal, lines(u + TAU / 128., 64., wide * 1.3) * smoothstep(.80, .90, v) * .55);
  // 가운데 네 잎
  float a4 = mod(u + TAU / 8., TAU / 4.) - TAU / 8.; vec2 leaf = vec2(a4 * v * 1.25, v - .30);
  float d = length(leaf * vec2(1., 1.15)); float bend = smoothstep(-.09, .02, leaf.y + .10);
  float clover = (smoothstep(.055, .012, abs(d - .125)) * bend + smoothstep(.13, .02, d) * .22) * (1. - uInner);
  float dots = smoothstep(.80, .98, noise(vec2(u * 26., v * 46.))) * smoothstep(.2, .5, v);
  float edge = smoothstep(.955, 1., v);
  // 물결에 어른거리는 빛
  vec2 w = vP.xz * 2.3 + vec2(uTime * .21, -uTime * .17); float ca = 1. - abs(sin(w.x + 1.7 * noise(w * 1.3 + uTime * .1)) * sin(w.y + 1.7 * noise(w * 1.1 - uTime * .12)));
  ca = pow(max(ca, 0.), 5.) * up * uSea.x;
  float pulse = uCrowd > 0 ? .0 : exp(-sq((v - uPulse.x) * 5.2)) * uPulse.y;
  vec3 film = .5 + .5 * cos(TAU * (vec3(.0, .33, .62) + nv * 1.15 + v * .35 + uTime * .013));
  vec3 c = body * (.035 + .085 * up * (1. - v * .4)) + rim * fres * .52;
  c += film * fres * .26;
  c += rim * canal * (.075 + .55 * pulse) + heart * clover * (.26 + .26 * open) + rim * dots * (.05 + .45 * pulse);
  c += rim * edge * (.24 + .85 * pulse) + rim * ca * .22 + body * pulse * .13;
  float alpha = clamp(.09 + .34 * fres + .16 * clover + .08 * edge, 0., .8);
  if (uInner > .5) { c *= .55; alpha *= .7; }
  if (side < 0.) { c *= .62; }
  c += uTop * .05 * up * uSea.x;
  float fog = exp(-max(vFar, 0.) * uSea.z); c *= fog; alpha *= fog * fog;
  o = clean(vec4(c, alpha) * (uCrowd > 0 ? 1. : uShow));
}
