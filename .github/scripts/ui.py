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
a('install','app/build/outputs/apk/debug/app-debug.apk'); start(); shot('ohne-karten-app')
import glob
for f in glob.glob('stub/build/outputs/apk/*/debug/*.apk'): a('install',f)

OCT='application/octet-stream'
def msg(uri='content://stub.alpha.part/part/1'): a('shell','input','keyevent','HOME'); a('shell','am','start','-a','android.intent.action.VIEW','-d',uri,'-t',OCT,'--grant-read-uri-permission')

ONCE=('Nur diesmal','Just once'); ALW=('Immer','Always'); CLR=('Standardeinstellungen löschen','Clear default preferences')
time.sleep(5)
start(); shot('start')
# Android merkt sich Alpha als zuletzt benutzt
msg(); time.sleep(2); tap('Alpha Karten'); tap(*ONCE); msg(); tap(*ALW); msg('content://stub.alpha.part/part/tour.gpx'); shot('vorher-messenger'); a('shell','input','keyevent','BACK')
start(); shot('status'); tap('Unbekannter Dateityp'); shot('dialog-alpha-oben'); tap('GPX Opener'); shot('S1')
if tap('Weiter'): shot('S1-dialog'); tap(*ALW); time.sleep(3); shot('S2-automatisch-zurueck')
if tap('Alpha Karten öffnen'): shot('S2-einstellungen'); a('shell','input','swipe','500','1800','500','600'); tap(*CLR); time.sleep(3); shot('S3-automatisch-zurueck')
if tap('Weiter'): shot('S3-dialog'); tap('GPX Opener'); tap(*ALW); shot('S3-fertig')
# XML: App ohne Zwischenschritt, Immer direkt an Alpha
for i in range(6):
    if not tap('Weiter'): break
    if i==0: tap('Alpha Karten'); tap(*ALW); time.sleep(3); shot('X-alpha-immer'); tap('Alpha Karten öffnen'); time.sleep(1); tap(*CLR); time.sleep(3); shot('X-geloescht'); tap('Weiter')
    tap('GPX Opener'); tap(*ALW); time.sleep(1)
shot('alles-fertig'); tap('Mit Beispieldatei testen'); shot('karten-auswahl'); a('shell','input','keyevent','BACK')
msg(); time.sleep(2); shot('messenger-danach'); a('shell','input','keyevent','BACK'); start(); shot('status-ende')
a('shell','cmd','uimode','night','yes'); start(); shot('dunkel')
print(a('logcat','-d','-s','AndroidRuntime:E','GpxOpener:V','PackageManager:I'))
