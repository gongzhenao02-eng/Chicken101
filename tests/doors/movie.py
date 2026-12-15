"""Build a labelled reel of six runs from the test-only camera."""
import subprocess
from pathlib import Path
labels=['66   SPORTS COMPLEX  /  S','53   COMMUNITY CENTER E  /  S','50   COMMUNITY CENTER W  /  S','58   VISITOR CENTER  /  S','57   ADMINISTRATION  /  W','06   ACADEMIC BUILDING  /  E']
filters=['drawbox=x=0:y=0:w=iw:h=46:color=0x102F35@0.94:t=fill']
for i,label in enumerate(labels):
    filters.append(f"drawtext=fontfile=/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf:text='DKU ONLINE    /    {label}':x=23:y=14:fontcolor=white:fontsize=17:enable='between(n,{i*21},{i*21+20})'")
out=Path('build/native/release/DKU-06-Walk.mp4')
subprocess.run(['ffmpeg','-nostdin','-loglevel','error','-y','-framerate','12','-i','build/doors/shots/D%04d.png','-frames:v','126','-vf',','.join(filters),'-c:v','libx264','-crf','16','-pix_fmt','yuv420p','-movflags','+faststart',out],check=True)
subprocess.run(['ffprobe','-v','error','-show_entries','stream=width,height,nb_frames,duration',out],check=True)
