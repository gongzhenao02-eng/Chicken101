#!/usr/bin/env bash
set -euo pipefail
src=build/cast/shots
dst=build/native/release/DKU-05-Motion.mp4
font=/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf
label="drawtext=fontfile=$font:y=11:fontsize=18:fontcolor=white"
ffmpeg -v error -y -framerate 12 -i "$src/W%04d.png" -framerate 12 -i "$src/G%04d.png" \
  -filter_complex "[0:v][1:v]hstack=inputs=2,drawbox=x=0:y=0:w=iw:h=42:color=0x102f35@0.91:t=fill,$label:x=24:text='Three.js    /    WEB',$label:x=984:text='Godot 4    /    NATIVE',$label:x=1650:text='01    /    WALK':enable='lt(t,8)',$label:x=1650:text='02    /    RUN':enable='between(t,8,15.99)',$label:x=1650:text='03    /    STOP':enable='gte(t,16)'" \
  -c:v libx264 -crf 16 -preset fast -pix_fmt yuv420p -movflags +faststart "$dst"
test "$(ffprobe -v error -select_streams v:0 -show_entries stream=nb_frames -of csv=p=0 "$dst")" = 198
ffprobe -v error -show_entries stream=width,height,nb_frames,duration "$dst"
