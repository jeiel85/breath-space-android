in vec2 vAt; out vec4 o;
uniform vec2 uHeartAt; uniform float uAura;
void main() {
  float asp = uRes.x / uRes.y, y = vAt.y; vec2 p = vec2((vAt.x - .5) * asp, y);
  float depth = uSea.y;
  vec3 c = mix(uDeep, uMid, smoothstep(-.05, .62, y - depth * .25)); c = mix(c, uTop, pow(smoothstep(.30, 1.12, y - depth * .30), 1.7));
  // 위에서 내려오는 빛줄기
  vec2 sun = vec2(.16, 1.42); vec2 q = p - sun; float an = atan(q.x, -q.y), far = length(q), ray = 0.;
  ray += noise(vec2(an * 9. + uTime * .035, uTime * .06)) * .6; ray += noise(vec2(an * 23. - uTime * .05, 4. + uTime * .09)) * .4;
  ray = pow(smoothstep(.36, .86, ray), 1.6) * exp(-max(far - .42, 0.) * 2.0) * smoothstep(1.3, .1, abs(an));
  c += (uTop * .75 + .05) * ray * uSea.x * .62;
  float bright = exp(-far * 2.6); c += uTop * bright * uSea.x * .6;
  // 물속의 옅은 덩어리
  float cloud = noise(p * 2.1 + vec2(uTime * .012, -uTime * .008)) * .6 + noise(p * 4.7 - vec2(uTime * .02, 0.)) * .4; c *= .86 + .28 * cloud;
  // 해파리의 빛이 물에 번진다
  vec2 g = p - uHeartAt; float gl = exp(-dot(g, g) * 14.) * .16 + exp(-dot(g, g) * 3.2) * .075; c += uBody * gl * uAura;
  o = clean(vec4(max(c, 0.), 1.)); o.a = 1.;
}
