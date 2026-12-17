#!/usr/bin/env python3
"""Compare transcriptions on identical synthetic utterances. No private speech."""
import sys, json, unicodedata as ud
from pathlib import Path
from statistics import median

def normalize(text):
    text=ud.normalize("NFC",text.casefold())
    return " ".join("".join(c if ud.category(c)[0] in 'LMN' else " " for c in text).split())

def dist(a,b):
    row=list(range(len(b)+1))
    for i,x in enumerate(a,1):
        prev=row
        row=[i]
        for j,y in enumerate(b,1):
            row.append(min(row[-1]+1,prev[j]+1,prev[j-1]+(x!=y)))
    return row[-1]

def stats(rows,key):
    ins=dels=0
    words=chars=word_errors=char_errors=0
    for r in rows:
        a,b=[normalize(r[k]) for k in ["ref",key]]
        words+=len(a.split())
        chars+=len(a.replace(" ",""))
        word_errors+=dist(a.split(),b.split())
        char_errors+=dist(a.replace(" ",""),b.replace(" ",""))
    return dict(words=words,word_errors=word_errors,wer=round(word_errors*100/words,1),cer=round(char_errors*100/chars,1),median_ms=round(median(r[key+"Ms"] for r in rows)))

if __name__=="__main__":
    for name in sys.argv[1:]:
        rows=[json.loads(s) for s in Path(name).read_text().splitlines()]
        print(name)
        for code in ["en","hi","mr","ta"]:
            group=[r for r in rows if r["code"]==code and "ref" in r]
            if not group:continue
            assert len({r["sha"] for r in group})==len(group)
            print(code,{key:stats(group,key) for key in ["before","candidate"]})
            for r in group:
                print(" ",r["ref"],"|",r["before"],"|",r["candidate"])
            for item in rows:
                if item["code"]==code and "coach" in item:print(" ",item["coach"])
