"""Emit compact native AE2 styles, or verify committed resources with --check.

Each menu opens at the physical member count (1..10 visible rows). These JSONs are
plain resource-pack-overridable AE2 styles, not a runtime JSON mutation shared by windows.
"""
from argparse import ArgumentParser
from pathlib import Path
import json

ROOT = Path(__file__).resolve().parents[1]

def layout(rows):
    def at(x,y):
        return {"left":x, "top":y}
    def label(key,x,y):
        return {"text":{"translate":"gui.ae2lpt.hub."+key}, "position":at(x,y)}
    def button(x,y,w,h):
        return {**at(x,y),"width":w,"height":h}
    width, row_top, inset = 196, 32, 8
    row_stride = 18 if rows >= 9 else 20
    footer_y = row_top + row_stride * rows + 4
    widgets = {"previous":button(53,footer_y,16,16),
               "next":button(127,footer_y,16,16)}
    widgets.update({f"member{i}":button(inset,row_top+row_stride*i,width-2*inset,18) for i in range(rows)})
    return {"includes":["common/common.json"],"generatedBackground":{"width":width,"height":footer_y+20},
            "text":{"dialog_title":label("members",inset,6),"summary":{"position":at(inset,19)},
                    "hint":{"position":at(33,footer_y+5)},
                    "page":{"position":at(84,footer_y+5)}},
            "widgets":widgets}

def main():
    arg=ArgumentParser()
    arg.add_argument("--check",action="store_true")
    check=arg.parse_args().check
    for version in ("1.21.1","26.1.2"):
        directory=ROOT/f"versions/neoforge-{version}/src/main/resources/assets/ae2/screens"
        for rows in range(1,11):
            stem="ae2lpt_hub_members"+(f"_{rows}" if rows<10 else "")
            path=directory/(stem+".json")
            data=layout(rows)
            if check:
                if json.loads(path.read_text(encoding="utf8"))!=data:
                    raise SystemExit(f"style drift: {path}")
            else:
                path.write_text(json.dumps(data,indent=2)+"\n",encoding="utf8")
    print("Verified 20 AE2 member list layouts." if check else "Generated 20 AE2 member list layouts.")

if __name__=="__main__":
    main()


