// A line of one texel of one color around the picture, inside its cell (GameShader.OUTLINE).
vec4 shade(vec2 pixel, vec4 color)
{
    float across = max(texel(pixel - vec2(1.0, 0.0)).a, texel(pixel + vec2(1.0, 0.0)).a);
    float along = max(texel(pixel - vec2(0.0, 1.0)).a, texel(pixel + vec2(0.0, 1.0)).a);
    bool line = color.a < 0.5 && max(across, along) >= 0.5;
    return line ? vec4(red, green, blue, amount) : color;
}
