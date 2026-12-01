// First pass of the glow preset of LibretroExample, written for the LionEngine project (GPL-3.0-or-later): the
// average of a texel and its four neighbors, at the size of the logical frame.
#if defined(VERTEX)

#if __VERSION__ >= 130
#define COMPAT_VARYING out
#define COMPAT_ATTRIBUTE in
#else
#define COMPAT_VARYING varying
#define COMPAT_ATTRIBUTE attribute
#endif

COMPAT_ATTRIBUTE vec4 VertexCoord;
COMPAT_ATTRIBUTE vec4 TexCoord;
COMPAT_VARYING vec2 vTexCoord;
uniform mat4 MVPMatrix;

void main()
{
    gl_Position = MVPMatrix * VertexCoord;
    vTexCoord = TexCoord.xy;
}

#elif defined(FRAGMENT)

#if __VERSION__ >= 130
#define COMPAT_VARYING in
#define COMPAT_TEXTURE texture
out vec4 FragColor;
#else
#define COMPAT_VARYING varying
#define FragColor gl_FragColor
#define COMPAT_TEXTURE texture2D
#endif

#ifdef GL_ES
#define COMPAT_PRECISION mediump
#else
#define COMPAT_PRECISION
#endif

uniform sampler2D Texture;
uniform COMPAT_PRECISION vec2 TextureSize;
COMPAT_VARYING vec2 vTexCoord;

void main()
{
    vec2 texel = 1.0 / TextureSize;
    vec3 sum = COMPAT_TEXTURE(Texture, vTexCoord).rgb;
    sum += COMPAT_TEXTURE(Texture, vTexCoord + vec2(texel.x, 0.0)).rgb;
    sum += COMPAT_TEXTURE(Texture, vTexCoord - vec2(texel.x, 0.0)).rgb;
    sum += COMPAT_TEXTURE(Texture, vTexCoord + vec2(0.0, texel.y)).rgb;
    sum += COMPAT_TEXTURE(Texture, vTexCoord - vec2(0.0, texel.y)).rgb;
    FragColor = vec4(sum / 5.0, 1.0);
}

#endif
