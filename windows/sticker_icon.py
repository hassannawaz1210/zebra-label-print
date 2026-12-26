from PIL import Image, ImageDraw

icon = Image.new("RGBA", (512,512))
draw = ImageDraw.Draw(icon)
def box(rect, radius, color):
    draw.rounded_rectangle(rect, radius, fill=color)

box((8,8,504,504),110,"#0956C9")
box((8,8,504,471),110,"#1476EA")
box((126,70,386,218),22,"#C7EDFF")
box((60,170,452,365),44,"#0C294F")
box((60,150,452,307),40,"#183D70")
box((335,190,400,209),9,"#52F3C4")
box((92,245,420,290),20,"#081C39")
box((124,264,388,447),14,"#9CD9FF")
box((124,264,388,432),14,"white")
for x,w in [(164,10),(185,20),(217,8),(235,14),(266,22),(301,8),(322,18)]:
    draw.rectangle((x,310,x+w,390),fill="#0C294F")
icon.save("PrintSticker.ico", sizes=[(n,n) for n in (16,20,24,32,40,48,64,96,128,256)])
