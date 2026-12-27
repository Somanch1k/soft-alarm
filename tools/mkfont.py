"""Подготовка шрифтов: python mkfont.py <папка, где fonts/text.ttf и fonts/num.ttf из google/fonts> app/res/font"""
import sys
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer
from fontTools import subset
s,o=sys.argv[1:3]
for src,w,name in(("text.ttf",400,"text"),("text.ttf",600,"text_bold"),("num.ttf",600,"num")):
    f=instancer.instantiateVariableFont(TTFont(f"{s}/fonts/{src}"),{"wght":w})
    go=set(f.getGlyphOrder())
    for t in f["cmap"].tables:
        if t.isUnicode() and hasattr(t,"cmap"):
            for u,n in list(t.cmap.items()):
                if 0x400<=u<0x500 and n+".loclRUS" in go: t.cmap[u]=n+".loclRUS"
    op=subset.Options(); op.layout_features=["kern","mark","mkmk","ccmp","tnum","locl","case"]; op.hinting=False
    q=subset.Subsetter(op); q.populate(unicodes=[*range(0x20,0x17f),*range(0x400,0x460),0x490,0x491,*range(0x2010,0x2027),0x2030,0x2039,0x203a,0x2116,0x20ac,0x2190,0x2192,0x2212,0x202f]); q.subset(f)
    f.save(f"{o}/{name}.ttf"); print(name,f["head"].unitsPerEm,f["OS/2"].sCapHeight)
