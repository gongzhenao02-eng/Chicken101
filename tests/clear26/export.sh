#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
out="$PWD/build/native/release"
cd build/clear26/shots
font=/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc
cmp walk-25/route.json walk-26/route.json
ffmpeg -hide_banner -loglevel error -y -framerate 30 -i walk-25/%04d.png -framerate 30 -i walk-26/%04d.png \
 -filter_complex "[0:v][1:v]hstack,pad=1920:796:0:76:color=0x102d33,drawbox=x=958:y=0:w=4:h=796:color=0x102d33:t=fill,drawtext=fontfile=$font:text='25    /    创新楼北侧':fontcolor=0xd3e3df:fontsize=28:x=34:y=23,drawtext=fontfile=$font:text='26    /    高清材质与局部透视':fontcolor=0xffdb92:fontsize=28:x=994:y=23,drawtext=fontfile=$font:text='DKU   ONLINE     /    IB':fontcolor=0x94b4af:fontsize=19:x=1660:y=28" \
 -c:v libx264 -crf 16 -preset veryfast -threads 3 -pix_fmt yuv420p -movflags +faststart -an "$out/Clear-Campus-26.mp4"
ffprobe -v error -show_entries stream=width,height,nb_frames,duration "$out/Clear-Campus-26.mp4"
# Keep screenshot pixels intact. Titles sit in a separate strip above the frames.
function compare_screens() {
  magick \( -size 1280x84 xc:'#102d33' -font "$font" -pointsize 30 -fill '#d3e3df' -gravity West -annotate +38+0 '25     /     原画面' \) \
    \( -size 1280x84 xc:'#102d33' -font "$font" -pointsize 30 -fill '#ffdb92' -gravity West -annotate +38+0 '26     /     晴廊' \) \
    +append \( "$1-25.png" "$1-26.png" +append \) \( "$2-25.png" "$2-26.png" +append \) \
    -background '#102d33' -append -depth 8 "$out/$3"
}
compare_screens gate ib Before-After-26.png
compare_screens ab-west ib-evening Sightlines-26.png
