// Fragment stage of the mosaic of the technical demos: squares of 8 pixels, each of the color of one of its pixels.
uniform sampler2D u_source;
uniform vec2 u_sourceSize;
varying vec2 v_texCoord;

void main()
{
    vec2 pixel = vec2(v_texCoord.x, 1.0 - v_texCoord.y) * u_sourceSize;
    vec2 cell = min(floor(pixel / 8.0) * 8.0 + 4.5, u_sourceSize - 0.5) / u_sourceSize;
    gl_FragColor = vec4(texture2D(u_source, vec2(cell.x, 1.0 - cell.y)).rgb, 1.0);
}
