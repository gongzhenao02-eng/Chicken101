shader_type spatial;
render_mode unshaded, cull_back;
uniform vec3 season : source_color = vec3(1.0);
void vertex(){
    // The palette is constant across instances. Convert linear light at
    // the vertices so that dense flower beds do not repeat it per pixel.
    if(OUTPUT_IS_SRGB) COLOR.rgb = pow(max(COLOR.rgb,vec3(0.)),vec3(.454545));
}
void fragment(){
    ALBEDO=COLOR.rgb*season;
}
