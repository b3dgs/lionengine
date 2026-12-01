// Second pass of the glow preset of LibretroExample, written for the LionEngine project (GPL-3.0-or-later): the
// original frame, sharp, plus the softened frame of the first pass, smooth, weighted by the parameter glow.
#pragma parameter glow "Glow strength" 0.5 0.0 1.0 0.05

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

uniform sampler2D BlurTexture;
uniform sampler2D OrigTexture;
COMPAT_VARYING vec2 vTexCoord;

#ifdef PARAMETER_UNIFORM
uniform COMPAT_PRECISION float glow;
#else
#define glow 0.5
#endif

void main()
{
    vec3 sharp = COMPAT_TEXTURE(OrigTexture, vTexCoord).rgb;
    vec3 soft = COMPAT_TEXTURE(BlurTexture, vTexCoord).rgb;
    FragColor = vec4(min(sharp + soft * glow, 1.0), 1.0);
}

#endif
