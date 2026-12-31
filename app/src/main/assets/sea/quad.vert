layout(location = 0) in vec3 aAt; out vec2 vAt; void main() { vAt = aAt.xy * .5 + .5; gl_Position = vec4(aAt.xy, .999, 1.); }
