in float vGlow, vSize; out vec4 o;
void main() { vec2 p = gl_PointCoord * 2. - 1.; float d = dot(p, p); if (d > 1.) discard; float a = smoothstep(1., .15, d) * vGlow; o = vec4(mix(uTop, uRim, .35 + .4 * uSea.w) * a * 1.5 + vec3(.05) * a, 0.); }
