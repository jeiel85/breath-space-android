uniform vec2 uRes, uProj;
uniform float uTime;
uniform vec4 uCam;            // 도는 각, 올려보는 각, 거리, 바라보는 높이
uniform vec2 uHist[33];       // 지난 숨: 부푼 정도, 몸의 높이. 0.12초 간격
uniform vec4 uBell;           // 부풀 때 반지름, 오므릴 때 반지름, 부풀 때 높이, 오므릴 때 높이
uniform vec4 uForm;           // 꼭대기의 둥글기, 네모난 정도, 가장자리 물결 수, 물결 깊이
uniform vec4 uTent;           // 촉수 길이, 굵기, 흔들림, 모이는 정도
uniform vec4 uArm;            // 입팔 길이, 너비, 주름, 벌어짐
uniform vec3 uBody, uRim, uHeart;
uniform vec4 uPulse;          // 빛의 자리(0 꼭대기, 1 갓 끝, 2 촉수 끝), 세기, 촉수 수, 입팔 수
uniform vec3 uTop, uMid, uDeep;
uniform vec4 uSea;            // 빛줄기, 깊이(0 수면 1 바닥), 흐림, 떠다니는 빛
uniform vec4 uMate[24];       // 먼 해파리의 자리와 크기
uniform vec4 uHue[24];        // 먼 해파리의 빛과 때
uniform int uCrowd;
uniform float uShow;           // 앞의 해파리가 드러난 정도
#define TAU 6.2831853
float sq(float x) { return x * x; }   // pow는 밑이 음수면 값이 정해지지 않는다
// 셈이 어긋난 점 하나가 번지는 빛을 타고 네모난 자국이 되지 않게 막는다
vec4 clean(vec4 c) { return c.r >= 0. && c.g >= 0. && c.b >= 0. && c.a >= 0. && c.r < 64. && c.g < 64. && c.b < 64. ? c : vec4(0); }
float hash(float n) { return fract(sin(n * 127.1) * 43758.5453); }
float hash2(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
float noise(vec2 p) { vec2 i = floor(p), f = fract(p); f = f * f * (3. - 2. * f); return mix(mix(hash2(i), hash2(i + vec2(1, 0)), f.x), mix(hash2(i + vec2(0, 1)), hash2(i + 1.), f.x), f.y); }
