// Fragment stage of the old photo of the technical demos: the lightness of the picture in the color of an old paper.
uniform sampler2D u_source;
varying vec2 v_texCoord;

void main()
{
    float light = dot(texture2D(u_source, v_texCoord).rgb, vec3(0.299, 0.587, 0.114));
    gl_FragColor = vec4(min(light * vec3(1.15, 1.0, 0.78), 1.0), 1.0);
}
