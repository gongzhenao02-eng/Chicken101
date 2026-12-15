// RFC 5545. Timed entries are instants; all-day boundaries are Shanghai dates.
const utc=v=>new Date(v).toISOString().replace(/[-:]/g,'').replace(/\.\d{3}/,'');
const ymd=v=>new Date(Date.parse(v)+28800000).toISOString().slice(0,10).replaceAll('-','');
const escapeText=s=>String(s).replace(/\\/g,'\\\\').replace(/\r\n|\r|\n/g,'\\n').replace(/[,;]/g,'\\$&');
function fold(line){
 let bytes=0,out='';
 for(const c of line){
   const n=new TextEncoder().encode(c).length;
   if(bytes+n>75){out+='\r\n ';bytes=1;}
   out+=c;bytes+=n;
 }
 return out;
}
export function calendarText(rows,owner,now=new Date()){
 const lines=['BEGIN:VCALENDAR','VERSION:2.0','PRODID:-//DKU Online//Campus Book 15//EN','CALSCALE:GREGORIAN'];
 for(const e of rows){
  const fmt=e.all_day?ymd:utc, ext=e.all_day?';VALUE=DATE:':':';
  lines.push('BEGIN:VEVENT','UID:'+ (e.target_key.startsWith('e:')?'public':owner)+'-'+e.target_key.replace(':','-')+'@campus.invalid',
    'DTSTAMP:'+utc(now),'SEQUENCE:'+Number(e.revision),'DTSTART'+ext+fmt(e.starts_at));
  if(e.ends_at)lines.push('DTEND'+ext+fmt(e.ends_at));
  lines.push('SUMMARY:'+escapeText(e.title),'STATUS:'+(e.cancelled?'CANCELLED':e.state==='WAIT'?'TENTATIVE':'CONFIRMED'));
  if(e.place)lines.push('LOCATION:'+escapeText([e.place,e.gate].filter(Boolean).join(' · ')));
  lines.push('END:VEVENT');
 }
 return [...lines,'END:VCALENDAR',''].map(fold).join('\r\n');
}
