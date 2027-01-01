import subprocess as sp,re,time,os,json,urllib.request as u
os.makedirs('shots',exist_ok=True); n=0
def a(*c,**k):
    r=sp.run(['adb',*c],capture_output=True,text=True,timeout=120); print('$',*c,'\n',(r.stdout+r.stderr)[-500:]); return r.stdout
def shot(name):
    global n; n+=1; time.sleep(2.5)
    open(f'shots/{n:02}-{name}.png','wb').write(sp.run(['adb','exec-out','screencap','-p'],capture_output=True).stdout)
    a('shell','uiautomator','dump','/sdcard/u.xml'); x=a('shell','cat','/sdcard/u.xml'); print('TEXT',re.findall(r' text="([^"]+)"',sp.run(['adb','shell','cat','/sdcard/u.xml'],capture_output=True,text=True).stdout))
def tap(*texts):
    a('shell','uiautomator','dump','/sdcard/u.xml'); x=sp.run(['adb','shell','cat','/sdcard/u.xml'],capture_output=True,text=True).stdout
    for t in texts:
        for m in re.finditer(r'<node [^>]*>',x):
            m=m[0]
            if re.search(rf'(text|content-desc)="{re.escape(t)}"',m,re.I):
                b=list(map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',m).groups()))
                a('shell','input','tap',str((b[0]+b[2])//2),str((b[1]+b[3])//2)); time.sleep(2); return True
    print('NOT FOUND',texts); return False
P='de.techtimo.gpxopener'
start=lambda:(a('shell','input','keyevent','HOME'),time.sleep(1),a('shell','am','start','-n',f'{P}/.StartActivity'),time.sleep(1))

for _ in range(60):
    if a('shell','getprop','sys.boot_completed').strip()=='1' and 'package:' in a('shell','pm','path','android'): break
    time.sleep(2)
time.sleep(25)
_a=a
def a(*c,**k):
    if c[0]=='install':
        for _ in range(5):
            if 'Success' in _a(*c): return
            time.sleep(8)
        return
    return _a(*c,**k)
a('install','app/build/outputs/apk/debug/app-debug.apk'); start(); shot('ohne-karten-app')
import glob
for f in glob.glob('stub/build/outputs/apk/*/debug/*.apk'): a('install',f)

OCT='application/octet-stream'
def msg(uri='content://stub.alpha.part/part/1'): a('shell','input','keyevent','HOME'); a('shell','am','start','-a','android.intent.action.VIEW','-d',uri,'-t',OCT,'--grant-read-uri-permission')

ONCE=('Nur diesmal','Just once'); ALW=('Immer','Always'); CLR=('Standardeinstellungen löschen','Clear default preferences')
time.sleep(5)

for i in range(6):
    start()
    if not tap('Weiter','Einrichten'): break
    tap('GPX Opener'); tap(*ALW); time.sleep(1)

down=lambda:a('shell','input','swipe','500','1800','500','500')
start(); shot('fertig'); down(); shot('fertig-unten'); tap('Mit Beispiel-Link testen'); shot('geo-dialog')
tap('Alpha Karten'); tap(*ALW); shot('geo-immer'); start(); shot('warnung'); down(); shot('warnung-unten')
a('shell','input','swipe','500','500','500','1800'); time.sleep(1); tap('Alpha Karten öffnen'); shot('einstellungen'); a('shell','input','swipe','500','1800','500','600'); tap(*CLR); time.sleep(3); shot('zurueck')
a('shell','am','start','-a','android.intent.action.VIEW','-d','geo:0,0?q=Berlin'); shot('fremder-geo-link')
print(a('logcat','-d','-s','AndroidRuntime:E','GpxOpener:V','PackageManager:I'))
