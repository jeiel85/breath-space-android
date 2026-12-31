in vec2 vAt; out vec4 o; uniform sampler2D uImage; uniform float uVeil, uLift;
vec3 soft(float l) { vec2 d = exp2(l) / uRes * .75; float a = l * 1.3; vec2 r = vec2(cos(a), sin(a)); vec2 e = vec2(-r.y, r.x);
  return (textureLod(uImage, vAt + r * d, l).rgb + textureLod(uImage, vAt - r * d, l).rgb + textureLod(uImage, vAt + e * d, l).rgb + textureLod(uImage, vAt - e * d, l).rgb) * .25; }
void main() {
  vec3 c = textureLod(uImage, vAt, 0.).rgb;
  if (uVeil > 0.) { float l = uVeil * 5.; vec3 b = (soft(l) + soft(l + .7) + soft(max(l - .7, 0.))) / 3.; c = mix(c, b, smoothstep(0., .25, uVeil)) * mix(1., .50, uVeil); }
  vec3 base = soft(7.);   // 물빛은 번지지 않고, 물보다 밝은 것만 번진다
  vec3 g = max(soft(2.) - base, 0.) * .26 + max(soft(3.) - base, 0.) * .26 + max(soft(4.) - base, 0.) * .26 + max(soft(5.) - base, 0.) * .26; c += g * 1.05 * (1. - uVeil);
  vec2 q = vAt - .5; c *= 1. - dot(q, q) * .55;
  c *= 1. + uLift; c = max(c, 0.); c = (c * (2.2 * c + .06)) / (c * (2.0 * c + .62) + .10);
  float n = hash2(gl_FragCoord.xy * .37 + fract(uTime) * 7.) + hash2(gl_FragCoord.yx * .53 + 3.) - 1.; o = vec4(c + n / 255. * 1.2, 1.);
}
