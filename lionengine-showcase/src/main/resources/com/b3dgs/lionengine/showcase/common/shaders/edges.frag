// Fragment stage of the edges of the technical demos: how much the lightness changes toward the right and the bottom.
uniform sampler2D u_source;
uniform vec2 u_sourceSize;
varying vec2 v_texCoord;

float lightness(vec2 place)
{
    return dot(texture2D(u_source, place).rgb, vec3(0.299, 0.587, 0.114));
}

void main()
{
    vec2 texel = 1.0 / u_sourceSize;
    float here = lightness(v_texCoord);
    float right = lightness(vec2(min(v_texCoord.x + texel.x, 1.0 - 0.5 * texel.x), v_texCoord.y));
    float under = lightness(vec2(v_texCoord.x, max(v_texCoord.y - texel.y, 0.5 * texel.y)));
    gl_FragColor = vec4(vec3(min((abs(right - here) + abs(under - here)) * 4.0, 1.0)), 1.0);
}
