// The picture mixed with one color, its opacity kept: the flash of a hit (GameShader.FLASH).
vec4 shade(vec2 pixel, vec4 color)
{
    return vec4(mix(color.rgb, vec3(red, green, blue), amount), color.a);
}
