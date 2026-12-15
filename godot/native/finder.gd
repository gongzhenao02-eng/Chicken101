extends RefCounted

static func fold(text):
    var q=""
    for i in range(text.length()):
        var c=text.unicode_at(i)
        if c>=65281 and c<=65374:c-=65248
        var x=String.chr(c)
        if x not in " 　\t\r\n-·_:/’'.,，。？?":q+=x
    return q.to_lower()

static func similar(a,b):
    if a.length()>b.length():return similar(b,a)
    if a.length()<5 or b.length()-a.length()>1:return false
    var i=0
    while i<a.length() and a[i]==b[i]:i+=1
    if a.length()!=b.length():return a.substr(i)==b.substr(i+1)
    return a.substr(i+1)==b.substr(i+1) or (i+1<a.length() and a[i]==b[i+1] and a[i+1]==b[i] and a.substr(i+2)==b.substr(i+2))

static func rank(row,q,short):
    if row[2]==q:return 0
    if q in row[3]:return 1
    if q in row[4]:return 2
    if short:return 9
    for n in row[3]:
        if n.contains(q):return 3
    for n in row[4]:
        if n.contains(q):return 4
    if row[5].contains(q):return 5
    if q.length()>=5 and q.length()<32:
        for n in row[3]+row[4]:
            if similar(q,n):return 6
    return 9

static func find(index,query):
    var q=fold(query)
    var results=[]
    if not q or q.length()>120:return results
    var room=false
    for prefix in ["ab","ib","lib","ccte","cctw"]:
        var code=q.trim_prefix(prefix)
        if q!=code and code.is_valid_int() and code.length()>=3 and code.length()<=5 and q not in ["lib1124","lib2008"]:
            q=prefix
            room=true
            break
    var short=q.length()<=2 and q.unicode_at(0)<128
    for row in index:
        var r=rank(row,q,short)
        if r==9:continue
        var why="room" if room else ["short","name","alias","name","alias","use","fuzzy"][r]
        if row[0]=="resource:clubs" and q in ["摄影社","photographyclub"]:why="photo"
        results.append({"id":row[0],"kind":row[1],"reason":why,"score":2*r+int(row[1]!="PLACE")})
    results.sort_custom(func(a,b):return a.id<b.id if a.score==b.score else a.score<b.score)
    return results
