"""Assemble only the captured loopback frames with descriptive section labels."""
from pathlib import Path
import subprocess
out=Path('build/spring15')
clips=[
    ('depart','01     SOUTH GATE      /      Three.js'),
    ('question','02     STUDENT      /      South Gate  •  Ask a host'),
    ('answer','03     ORGANIZER      /      Reply in the same thread'),
    ('return','04     CAMPUS      /      Return to the saved position'),
    ('before','05     PHOTO WALK      /      Before the change'),
    ('after','06     PHOTO WALK      /      Updated meeting point')]
args=['ffmpeg','-y','-loglevel','error']
graph=[]
for i,(name,label) in enumerate(clips):
    args+=['-i',str(out/'shots'/(name+'.mp4'))]
    graph.append(f"[{i}:v]scale=1120:800:force_original_aspect_ratio=decrease,pad=1120:862:(ow-iw)/2:(800-ih)/2:color=0x0a2735,setsar=1,drawtext=font=DejaVuSans:fontsize=21:fontcolor=0xe1f6e7:x=31:y=819:text='{label}'[v{i}]")
graph.append(''.join('[v%d]'%i for i in range(len(clips)))+'concat=n=6:v=1:a=0[result]')
subprocess.run(args+['-filter_complex',';'.join(graph),'-map','[result]','-an','-pix_fmt','yuv420p','-c:v','libx264','-preset','fast','-crf','17','-movflags','+faststart',str(out/'Campus-15.mp4')],check=True)
