shader_type spatial;
render_mode specular_disabled;
uniform bool inside;
uniform vec3 base : source_color;
varying vec2 grain;
void vertex(){
    grain=(MODEL_MATRIX*vec4(VERTEX,1.0)).xz;
}
void fragment(){
    vec2 grid=grain*(inside?vec2(.415,1.822):vec2(.5,.76923));
    grid.x+=.5*mod(floor(grid.y),2.);
    vec2 st=fract(grid);
    vec2 joint=min(st,1.-st);
    vec2 pixel=max(fwidth(grid),vec2(.0001));
    float groove=min(smoothstep(.0,pixel.x+.004,joint.x),smoothstep(.0,pixel.y+.006,joint.y));
    float tile=fract(dot(floor(grid),vec2(.381,.703)));
    float grainTone=.915+.085*tile+.023*cos(19.*st.y+tile*11.);
    ALBEDO=base*mix(grainTone*(.84+.16*groove),.94,smoothstep(.035,.21,max(pixel.x,pixel.y)));
}
