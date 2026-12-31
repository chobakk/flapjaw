#!/usr/bin/env python3
"""Plays Flapjaw on a real phone or emulator through adb and fails on a crash, a freeze or a missing screen.

Needs only Python 3 and adb. Turn on USB debugging, plug the phone in, unlock it, then for example:
    python tools/phone_test.py --apk flapjaw.apk
Pictures and the phone's log go to build/phone. Extra options:
    --fresh         wipe the app's data first (this deletes the clips and settings on that phone!)
    --video a.mp4   also make a clip from this video through the phone's file picker
    --persian       play in Persian, as the app comes, instead of English
    --bazaar        the APK is the one for the Cafe Bazaar store
    --only game     run just some parts: home,sound,settings,video,own,films,room,game,shop
"""
import argparse, json, os, re, subprocess, sys, time
import xml.etree.ElementTree as ET

BAZAAR = '--bazaar' in sys.argv
APP = 'com.chobakk.ververoo' if BAZAAR else 'com.flapjaw.game'
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
LANG = os.path.join(ROOT, 'app/src/main/assets/lang')
TEXTS = {'en': {}, 'fa': {}}
for code, texts in TEXTS.items():
    for name in os.listdir(os.path.join(LANG, code)):
        with open(os.path.join(LANG, code, name), encoding='utf-8') as f: texts.update(json.load(f))


def T(key, *args, code='fa' if '--persian' in sys.argv else 'en'):
    s = TEXTS[code][key]
    for i, a in enumerate(args): s = s.replace('{%d}' % i, str(a))
    return s


class Broken(Exception): pass


class Node:
    def __init__(self, e):
        self.text, self.desc, self.kind = e.get('text', '').strip('\u200f'), e.get('content-desc', ''), e.get('class', '')
        self.pkg, self.on, self.checked = e.get('package', ''), e.get('enabled') == 'true', e.get('checked') == 'true'
        self.id, self.rolls = e.get('resource-id', ''), e.get('scrollable') == 'true'; self.click = e.get('clickable') == 'true'
        self.l, self.t, self.r, self.b = map(int, re.findall(r'-?\d+', e.get('bounds', '[0,0][0,0]')))
        self.x, self.y = (self.l + self.r) // 2, (self.t + self.b) // 2


class Phone:
    def __init__(self, serial, out):
        self.base = ['adb'] + (['-s', serial] if serial else [])
        self.out, self.n, self.began, self.list, self.page, self.told, self.fetches = out, 0, time.time(), None, [], set(), None
        os.makedirs(out, exist_ok=True)
        self.api = int(self.sh('getprop ro.build.version.sdk'))
        self.w, self.h = map(int, re.findall(r'(\d+)x(\d+)', self.sh('wm size'))[-1])

    def adb(self, *a, timeout=120, check=True):
        p = subprocess.run(self.base + list(a), stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=timeout)
        if check and p.returncode: raise Broken('adb %s: %s' % (' '.join(a), p.stdout.decode('utf-8', 'replace')[-400:]))
        return p.stdout

    def sh(self, cmd, check=False, timeout=120): return self.adb('shell', cmd, check=check, timeout=timeout).decode('utf-8', 'replace').strip()

    def say(self, s): print('%6.1f  %s' % (time.time() - self.began, s), flush=True)

    def nodes(self, seconds=60):
        """What is on screen. uiautomator waits for a calm moment, which a screen with a running clock never has."""
        last = ''; end = time.time() + seconds
        while time.time() < end:
            if last: self.health(); time.sleep(0.5)
            last = self.sh('rm -f /data/local/tmp/ui.xml; uiautomator dump /data/local/tmp/ui.xml')
            xml = self.sh('cat /data/local/tmp/ui.xml')
            if xml.startswith('<?xml'):
                try:
                    all_ = [Node(e) for e in ET.fromstring(xml).iter('node')]
                    self.list = max((n for n in all_ if n.rolls and n.b > n.t), key=lambda n: n.b - n.t, default=None); self.page = all_; return all_
                except ET.ParseError as e: last = str(e)
        self.health()
        raise Broken('screen could not be read: ' + last)

    def health(self):
        log = self.adb('logcat', '-d', '-v', 'time', '-b', 'main,system,crash', check=False, timeout=60).decode('utf-8', 'replace')
        lines = log.splitlines()
        for l in lines:
            if ' 3D' in l and 'lapjaw' in l and l not in self.told: self.told.add(l); self.say('phone: ' + l[l.index('/') + 1:])
            if 'GL error' in l and 'lapjaw' in l: raise Broken(l)
        for i, l in enumerate(lines):
            if ('FATAL EXCEPTION' in l and any(APP in x for x in lines[i:i + 4])) or ('ANR in ' + APP) in l or ('Fatal signal' in l and 'flapjaw' in l) or '>>> ' + APP + ' <<<' in l:
                raise Broken('the app broke:\n' + '\n'.join(lines[i:i + 45]))
        for _ in range(3):  # pidof comes back empty now and then on a busy phone
            if self.pid(): return
            time.sleep(1)
        raise Broken('the app is not running')

    def memory(self):
        m = self.sh('dumpsys meminfo ' + APP); self.say('memory in KB: ' + ', '.join('%s %s' % x for x in re.findall(r'^ *(Java Heap|Native Heap|Graphics|GL mtrack|TOTAL PSS|TOTAL):? +(\d+)', m, re.M)))

    def pid(self): return self.sh('pidof ' + APP)

    def shot(self, name):
        self.n += 1
        path = os.path.join(self.out, '%02d-%s.png' % (self.n, name))
        png = self.adb('exec-out', 'screencap', '-p')
        with open(path, 'wb') as f: f.write(png)
        self.say('shot ' + os.path.basename(path)); self.health()
        return int.from_bytes(png[16:20], 'big'), int.from_bytes(png[20:24], 'big')

    def tap(self, x, y): self.sh('input tap %d %d' % (x, y)); time.sleep(0.35)
    def back(self): self.sh('input keyevent 4'); time.sleep(0.5)
    def swipe(self, down=True, inner=False):
        # Near the edge, where no slider can catch it; some lists start further in. On a small phone the list ends above the lower buttons
        t, b = (self.list.t, self.list.b) if self.list else (0, self.h); edge = (b - t) // 10
        a = min(self.h * 7 // 10, b - edge); b = max(a - self.h * 4 // 10, t + edge); y = a if down else b
        # On a phone too slow for the moves in between, a swipe that begins on a button presses it
        free = lambda x: not any(n.click and n.l <= x < n.r and n.t <= y < n.b for n in self.page)
        x = next(filter(free, [self.w * k // 100 for k in ((7, 93, 50) if inner else ()) + (3, 97, 7, 93)]), self.w // 30)
        self.sh('input swipe %d %d %d %d 400' % (x, y, x, b if down else a)); time.sleep(0.6)

    @staticmethod
    def find(nodes, want):
        """want: a text, or a function on a node."""
        test = want if callable(want) else lambda n: want in (n.text, n.desc)
        return [n for n in nodes if n.r > n.l and n.b > n.t and test(n)]

    def see(self, want, seconds=20, what=None, scroll=False):
        end = time.time() + (max(seconds, 180) if scroll else seconds); down = True; before = None; stuck = 0
        while True:
            try: nodes = self.nodes()
            except Broken as e:  # a text that changes all the time, like a percentage, is still worth waiting for
                if 'could not be read' not in str(e) or time.time() > end: raise
                continue
            hits = self.find(nodes, want)
            if hits: return hits[-1]
            if time.time() > end:
                self.shot('missing'); self.health()
                raise Broken('not on screen: %s. There is: %s' % (what or want, [n.text or n.desc for n in nodes if n.text or n.desc]))
            if scroll:
                now = [(n.text, n.y) for n in nodes]
                stuck = stuck + 1 if now == before else 0
                if stuck and stuck % 2 == 0: down = not down  # the first time it may only have been a swipe that a slow phone missed
                before = now; self.swipe(down, stuck % 4 > 0)
            else: time.sleep(0.4)

    def press(self, want, seconds=20, what=None, scroll=False):
        n = self.see(want, seconds, what, scroll)
        if not n.on: raise Broken('greyed out: %s' % (what or want))
        # Something half under the bottom button would send the tap to that button
        if scroll and n.y > self.h * 82 // 100: self.swipe(); n = self.see(want, seconds, what, True)
        self.tap(n.x, n.y); return n

    def home_again(self):
        """Closes what another app shows in front of the game: one back too many would leave the game's page."""
        for _ in range(3):
            self.back(); time.sleep(1)
            if any(n.pkg == APP and n.r > n.l for n in self.nodes()): return
        raise Broken('the game did not come back')

    def gone(self, want, seconds=30):
        """Waits for the next page: read too early, the old one would pass for it."""
        end = time.time() + seconds
        while time.time() < end:
            try:
                if not self.find(self.nodes(), want): return
            except Broken as e:
                if 'could not be read' not in str(e): raise
            time.sleep(0.4)
        raise Broken('still on screen: %s' % want)

    def pause(self):
        """If the film hasn't ended by itself."""
        for n in self.find(self.nodes(), T('editor.pause')): self.tap(n.x, n.y)

    def has(self, want): return bool(self.find(self.nodes(), want))

    def write(self, s):
        for _ in range(3):  # a slow phone swallows a letter or types it twice
            self.sh("input text '%s'" % s.replace(' ', '%s')); time.sleep(0.4)
            if self.find(self.nodes(), lambda n: n.kind.endswith('EditText') and n.text == s): return
            self.sh('input keyevent 123' + ' 67' * 40)
        raise Broken('the keyboard could not write ' + s)
    def keyboard(self): return 'mInputShown=true' in self.sh('dumpsys input_method')
    def hide_keyboard(self):
        if self.keyboard(): self.back()

    def start(self):
        took = re.findall(r'TotalTime: (\d+)', self.sh('am start -W -n %s/com.flapjaw.game.MainActivity' % APP)); self.say('first picture after %s ms' % ' '.join(took)); fa = T('home.play', code='fa')
        if self.see(lambda n: n.text in (T('home.play'), fa), 40, 'the first screen').text == fa and '--persian' not in sys.argv:
            self.shot('first-open'); self.press(T('home.settings', code='fa')); self.press('فارسی'); self.press('English'); self.see(T('lang.save')); self.home()
        if not BAZAAR and self.fetches is None: self.fetches = self.fetching(False)  # a public release must not arrive in the middle of the test

    def fetching(self, on):
        """The switch for updates. Says how it stood."""
        self.press(T('home.settings')); self.press(T('about.title'), scroll=True); n = self.see(lambda n: n.text.startswith(T('about.auto') + '\n'), scroll=True)
        if n.checked != on: self.press(lambda n: n.text.startswith(T('about.auto') + '\n'), scroll=True, what='the switch for updates'); self.see(lambda n: n.text.startswith(T('about.auto') + '\n') and n.checked == on, 10, 'the switch in its new place')
        self.home(); return n.checked

    def loud(self, want, what, seconds=8):
        """The emulator has no sound card, so this looks for the game's threads that feed the tune or a film. (Android's own list also has button sounds, long after they ended.)"""
        end = time.time() + (seconds if want else 3)  # a sound may take a moment to start or fade
        while True:
            all_ = self.sh('cat /proc/%s/task/*/comm' % (self.pid() or 'none')).splitlines(); on = [l for l in all_ if l in ('music', 'player')]
            if bool(on) == want: return self.say('%s: %d players running' % (what, len(on)))
            if 'tune' in all_: end = max(end, time.time() + 8)  # the tune is still being written, once after installing
            if time.time() > end: break
            time.sleep(1)
        raise Broken('%s is %s. Threads: %s' % (what, 'silent' if want else 'not silent', ' '.join(sorted(all_))))

    def allow(self):
        """The system's own permission question."""
        n = self.see(lambda n: 'permission' in n.pkg or 'packageinstaller' in n.pkg, 10, 'permission question'); time.sleep(0.5)
        self.press(lambda n: re.search(r'permission_allow(_foreground_only)?_button$', n.id), 10, 'the button that allows it')

    def home(self):
        for _ in range(8):
            nodes = self.nodes()
            if self.find(nodes, T('home.play')): return
            leave = self.find(nodes, T('leave.yes'))
            if leave: self.tap(leave[-1].x, leave[-1].y)
            else: self.back()
        raise Broken('the way back to the first screen is gone')


# ---- parts ----

def home(p):
    p.shot('home')
    if int(p.sh('getprop ro.opengles.version') or 0) >= 0x30000:
        end = time.time() + 60
        while not any('3D on:' in l for l in p.told):
            if time.time() > end or any('no 3D' in l for l in p.told): raise Broken('the 3D theatre is not on')
            time.sleep(1); p.health()
    p.press(T('home.how')); p.see(T('how.ok')); p.shot('how-to'); p.press(T('how.ok')); p.see(T('home.play'))


def sound(p):
    time.sleep(5); p.loud(True, 'the menu tune'); p.press(T('home.settings')); tick = lambda n: n.text.startswith(T('set.music') + '\n')
    p.press(tick, scroll=True); time.sleep(1.5); p.loud(False, 'the menu with music switched off'); p.press(tick, scroll=True); time.sleep(1.5); p.loud(True, 'the tune switched on again')
    p.back(); p.press(lambda n: T('home.music.off') in (n.text, n.desc)); time.sleep(1.5); p.loud(False, 'the first page with music switched off'); p.press(lambda n: T('home.music.on') in (n.text, n.desc)); time.sleep(1.5); p.loud(True, 'the tune switched on again')
    p.sh('input keyevent 3'); time.sleep(2); p.loud(False, 'the phone after leaving the game'); p.sh('am start -W -n %s/com.flapjaw.game.MainActivity' % APP); p.home()


def settings(p):
    p.press(T('home.settings')); p.see(lambda n: n.text.startswith(T('set.music') + '\n')); p.shot('settings')
    p.press(lambda n: n.text == 'English'); p.see(T('lang.save')); p.shot('language')
    p.press(T('lang.save')); p.see(T('lang.which')); p.shot('translate'); p.back(); p.see(T('lang.save'))
    p.back(); p.press(T('set.mic.open'), scroll=True); p.see(T('mic.clap')); p.shot('mic')
    p.press(T('mic.clap')); time.sleep(1)
    if p.has(T('mic.allow')): p.shot('mic-ask'); p.press(T('mic.allow')); p.allow()
    time.sleep(2); p.shot('mic-clapping')
    p.see(lambda n: n.text in (T('mic.again'), T('rec.fail')), 25, 'the end of the clapping'); p.shot('mic-done')
    if p.has(T('rec.fail')): raise Broken('the microphone does not work')
    p.press(T('mic.play'), scroll=True); time.sleep(2); p.shot('mic-playback'); p.see(T('mic.again'), 20, scroll=True); p.back()
    p.press(T('about.title'), scroll=True); p.shot('about'); p.see(T('about.privacy'), scroll=True)
    if BAZAAR:
        if p.has(T('about.check')) or p.has(lambda n: n.text.startswith(T('about.auto'))): raise Broken('the store version offers updates')
    elif not p.has(T('about.get')): p.press(T('about.check'), scroll=True); p.see(lambda n: n.text in (T('about.latest'), T('about.offline'), T('about.get')), 30, 'the answer about updates'); p.shot('about-checked')
    p.press(T('set.fonts'), scroll=True); p.see('Lalezar'); p.shot('licences'); p.home()


def films(p):
    p.press(T('home.clips')); p.see(T('own.title')); p.shot('films')
    for name in ('nobody', 'lift'):  # one acted in 3D, one made of paper
        p.press(lambda n: n.desc.startswith(T('scenes.%s.title' % name)), scroll=True, what='the film ' + name); p.see(T('editor.watch')); p.shot('film-' + name)
        p.press(T('editor.watch')); p.see(T('editor.stop'), 40); time.sleep(4); p.shot('film-running-' + name)
        hit = p.find(p.nodes(), T('editor.stop'))
        if hit: p.tap(hit[0].x, hit[0].y)
        p.see(T('editor.watch'), 90); p.back(); p.see(T('own.title'), scroll=True)  # on a slow machine the film may just have ended, and the tap starts it again: then until its end
    p.home()


def video(p, path):
    """A film from a video: file picker, best scenes, people, then the editor, save, share, and a game with exactly this film."""
    name = 'flapjawtest.mp4'
    p.adb('push', path, '/sdcard/Download/' + name)
    if p.api >= 29: p.sh('content call --method scan_volume --uri content://media --arg external_primary')
    else: p.sh('am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Download/' + name)
    p.press(T('own.title')); time.sleep(1)
    if p.has(T('own.new')): p.shot('own-films'); p.press(T('own.new'))  # films from before are shown first
    p.see(lambda n: 'documentsui' in n.pkg, 20, 'the file picker'); time.sleep(1); p.shot('picker')
    it = lambda n: name in n.text
    if not p.has(it):
        p.press(lambda n: n.desc in ('Show roots',), what='the menu of the picker'); time.sleep(1)
        p.press(lambda n: n.text in ('Downloads', 'Videos') and 'documentsui' in n.pkg, what='Downloads'); time.sleep(1)
    p.press(it, what='the test video')
    time.sleep(1); p.shot('looking')
    p.sh('input keyevent 26'); time.sleep(4); p.sh('input keyevent 224; wm dismiss-keyguard'); time.sleep(1)  # goes on with the screen off
    asks = lambda n: p.api >= 33 and 'permission' in n.pkg  # may the game say that the film is ready? Asked once, when the first is made
    ready = lambda n: n.text in (T('own.play_scene'), T('own.play'))
    p.see(lambda n: ready(n) or asks(n), 600, 'the scenes')
    if p.has(asks): p.allow()
    p.see(ready, 1500, 'the scenes')
    if p.has(T('own.play')): p.shot('straight-to-people'); p.back(); p.see(T('own.play_scene'), 30)  # one whole scene is made at once
    time.sleep(3); p.shot('scenes')
    p.press(lambda n: n.desc.startswith(T('own.watch', 1)), what='the first scene'); time.sleep(4); p.shot('scene-running'); p.press(T('own.back'))
    p.press(T('own.part'), scroll=True); p.see(T('editor.use_part'), 30, scroll=True); time.sleep(4); p.shot('part')
    p.press(T('editor.end_less'), scroll=True); p.press(T('editor.play'), scroll=True); time.sleep(2); p.shot('part-playing')
    p.press(T('editor.use_part'), 30, scroll=True); time.sleep(2)
    if p.has(asks): p.allow(); time.sleep(1)
    p.shot('making')
    p.see(T('own.play'), 1500); time.sleep(3); p.shot('people')
    p.press(T('editor.play'), what='the film with its windows'); time.sleep(2); p.shot('people-playing')
    p.pause()
    holds = lambda n: n.desc.startswith(T('own.hold_who', '@').split('@')[0]); hit = p.see(holds, 20, 'the buttons to hold') and p.find(p.nodes(), holds)[0]
    p.sh('input swipe %d %d %d %d 2500' % (hit.x, hit.y, hit.x, hit.y)); time.sleep(1); p.shot('people-held')
    p.pause()
    p.press(T('own.person_add'), scroll=True); p.see(T('own.window_give'), scroll=True); p.shot('people-window'); p.press(T('own.window_hear'), scroll=True); time.sleep(2); p.press(T('editor.delete'), scroll=True); p.press(T('editor.undo'), scroll=True)
    p.press(T('own.done')); p.see(T('own.kept_here'), 60); p.shot('film-kept'); p.press(lambda n: n.desc.startswith(T('editor.edit') + ', '), what='edit the film'); p.see(T('own.play'), 30); time.sleep(2)
    p.press(lambda n: n.desc.startswith(T('own.listen', '').strip()), scroll=True, what='a voice to hear'); p.loud(True, 'the voice of a person'); p.shot('people-listening')
    p.press(T('editor.people_more'), scroll=True); time.sleep(3); p.shot('people-one-more')
    p.press(T('own.fix'), scroll=True); p.see(T('editor.edit_clip'), 30); time.sleep(2); p.shot('editor-lines')
    p.press(T('editor.play')); time.sleep(2); p.shot('editor-playing')
    p.pause()
    p.press(T('editor.voices')); p.see(T('editor.add_voice'), scroll=True); p.shot('editor-voices')
    p.press(T('editor.find_go'), scroll=True); time.sleep(1); p.shot('finding-voices'); p.see(T('editor.find_go'), 120, scroll=True)
    p.press(T('editor.sound')); p.see(T('editor.hear')); p.shot('editor-sound')
    p.press(T('editor.preview')); p.see(T('editor.stop'), 60); time.sleep(1); p.shot('editor-preview')
    p.press(T('editor.story')); f = p.press(lambda n: n.kind.endswith('EditText'), what='a text field'); p.shot('editor-story')
    title = p.find(p.nodes(), lambda n: n.kind.endswith('EditText'))[0]; p.tap(title.x, title.y); p.sh('input keyevent 123' + ' 67' * 40); p.write('Test film'); p.hide_keyboard()
    p.press(T('editor.save')); p.see(T('editor.share'), 120, scroll=True); p.shot('clip')
    p.press(T('editor.share'), scroll=True); p.press(T('editor.rights_yes')); p.see(lambda n: APP not in n.pkg and n.text, 30, 'the share sheet'); time.sleep(1); p.shot('share'); p.home_again()
    p.see('Test film', 20, scroll=True)
    for again in (3, 2, 1, 0):  # reading the screen can take longer than this short film
        p.press(T('editor.watch'), 60, scroll=True); time.sleep(3); p.shot('clip-running')
        hit = p.find(p.nodes(), T('editor.stop'))
        if hit: p.tap(hit[0].x, hit[0].y); break
        if not again: raise Broken('the film never ran')
    p.press(T('own.play_film'), scroll=True); p.see(T('lobby.who')); p.see(T('rules.films.n', 1), scroll=True); p.shot('game-with-own-film')
    p.press(T('rules.change'), scroll=True); p.see(T('own.title'), scroll=True); p.see('Test film', scroll=True); p.shot('rules-with-own-film'); p.press(T('ok')); p.see(T('lobby.start')); p.home()


def own(p):
    """A whole game with the film that the part before made."""
    who = ['Mira', 'Jonas']
    p.press(T('home.clips')); p.press(lambda n: n.desc.startswith('Test film') or n.text == 'Test film', scroll=True, what='the own film'); p.press(T('own.play_film'), scroll=True); p.see(T('lobby.who')); names(p, who, False)
    play(p, who, 'own-', True); p.home()


def room(p):
    """Opening a room, and everything in the waiting room that one phone can show."""
    p.press(T('home.join')); p.see(T('join.go')); p.shot('join'); p.home()
    p.press(T('home.open')); p.press(lambda n: n.kind.endswith('EditText'), what='the name field')
    p.sh('input keyevent 123' + ' 67' * 12); p.write('Hana'); p.shot('open-room'); p.hide_keyboard()
    p.press(T('open.go')); p.see(T('lobby.room'), 30); p.see('Hana', scroll=True); p.shot('waiting-room'); p.swipe(False); p.swipe(False); changes(p)
    p.press(T('lobby.chat'), scroll=True); p.press(lambda n: n.kind.endswith('EditText'), what='the chat field'); p.write('hello'); p.press(T('chat.send')); p.hide_keyboard(); p.see('hello'); p.shot('chat'); p.back()
    p.press(T('lobby.tables'), scroll=True); p.see(T('mini.title')); p.shot('small-games')
    if BAZAAR and p.has(T('mini.cards.name')): raise Broken('the store version has a game with chips')
    for g in ('feed', 'pairs') if BAZAAR else ('cards', 'wheel', 'dice', 'feed', 'pairs'):
        p.press(lambda n: n.desc.startswith(T('mini.%s.name' % g) + '.') or n.text == T('mini.%s.name' % g), scroll=True, what=g); p.see(T('mini.help')); time.sleep(0.5)
        for step in (T('mini.join'), T('mini.start'), T('mini.wheel.0'), T('mini.wheel.spin'), T('mini.dice.roll')):
            hit = p.find(p.nodes(), lambda n: step in (n.text, n.desc) and n.on)
            if hit: p.tap(hit[-1].x, hit[-1].y); time.sleep(0.8)
        p.shot('small-' + g); p.back(); p.see(T('mini.title'))
    p.home()


def changes(p):
    """What Android changes under a running game: the game must still be there."""
    old = p.sh('settings get system font_scale'); dpi = int(re.findall(r'\d+', p.sh('wm density'))[-1])
    cut = 'com.android.internal.display.cutout.emulation.double'
    for name, do, undo in (('dark', 'cmd uimode night yes', 'cmd uimode night no'),
                           ('big-text', 'settings put system font_scale 1.3', 'settings put system font_scale ' + ('1.0' if old == 'null' else old)),
                           ('big-everything', 'wm density %d' % (dpi * 9 // 8), 'wm density reset'),
                           ('system-look', 'cmd overlay enable ' + cut, 'cmd overlay disable ' + cut)):  # what a new wallpaper sets off as well
        p.say('%s: %s' % (name, p.sh(do) or 'ok')); time.sleep(3)
        try: p.see(T('lobby.room'), what='the room after ' + name); p.shot('changed-' + name)
        finally: p.sh(undo); time.sleep(3)
        p.see(T('lobby.room'), what='the room after ' + name + ' was undone')


def names(p, who, go=True):
    if go: p.press(T('home.play'))
    p.see(T('lobby.who'))
    there = [w for w in who if p.has(w)]
    for w in who:
        if w in there: continue
        p.press(lambda n: n.kind.endswith('EditText'), what='the name field'); p.write(w); p.press(T('lobby.add')); time.sleep(0.4)
    p.shot('names'); p.hide_keyboard(); [p.see(w) for w in who]


def rules(p, film):
    p.press(T('rules.change'), scroll=True); p.see(T('rules.title')); p.shot('rules')
    for _ in range(8):
        n = p.see(T('rules.fewer'))
        if not n.on: break
        p.tap(n.x, n.y)
    p.press(film, scroll=True); p.shot('rules-films')
    p.press(T('ok')); p.see(T('lobby.start'))


def play(p, who, tag='', keep=False):
    p.press(T('lobby.start')); p.see(T('cast.go'), 20); p.shot(tag + 'cast'); p.press(T('cast.go'))
    record(p, who, tag)
    p.shot(tag + 'premiere'); first = True; after = (T('premiere.vote'), T('premiere.on'), T('premiere.next'))
    while True:
        p.press(T('premiere.go') if first else T('premiere.next')); time.sleep(1); p.shot(tag + 'title-card')
        n = p.see(T('cinema.full'), 90)
        if first and (keep or not tag):
            # Without a look in between: reading a moving screen can take as long as the film
            p.tap(n.x, n.y); time.sleep(2); wide = p.shot(tag + 'full-screen')
            for _ in range(3):  # caught while it was turning
                if wide[0] < wide[1]: time.sleep(2); wide = p.shot(tag + 'full-screen')
            if wide[0] < wide[1]: raise Broken('full screen is still upright')
            # A few tomatoes at the film: a tap on it throws one
            for x in (4, 5, 6): p.tap(wide[0] * x // 10, wide[1] * 4 // 10)
            p.shot(tag + 'throws'); time.sleep(3); p.shot(tag + 'full-screen-later'); out = p.find(p.nodes(), T('cinema.exit'))
            if out: p.tap(out[0].x, out[0].y); time.sleep(3)
        p.shot(tag + 'film')
        if first and not tag: p.see(lambda n: n.text in after, 60, 'the end of the film')
        else:  # a slow machine may take as long as the film to find the button
            n = p.see(lambda n: n.text in (T('cinema.skip'),) + after)
            if n.text == T('cinema.skip'): p.tap(n.x, n.y)
        p.see(lambda n: n.text in after, 20, 'what comes after the film'); p.shot(tag + 'credits')
        if first and not tag: p.see(lambda n: n.text in [T('toss.tomatoes.one', 1)] + [T('toss.tomatoes', i) for i in (2, 3)], what='how many tomatoes were thrown', scroll=True)
        if first and (keep or not tag): save(p, tag)
        first = False
        if not p.has(T('premiere.next')): break
    if p.has(T('premiere.vote')): p.press(T('premiere.vote')); vote(p, who, tag)
    else: p.press(T('premiere.on'))  # two people in one film have nobody to choose between
    end = lambda n: n.text in (T('results.final'), T('results.end')); p.see(end, 20); time.sleep(4); p.shot(tag + 'results'); p.press(end, what='the end'); p.see(T('final.again'), 40); time.sleep(1); p.shot(tag + 'final')


def save(p, tag=''):
    """The finished film goes to the gallery, and can be sent on from there."""
    p.press(T('save.do'), scroll=True)
    if p.api < 29 and 'WRITE_EXTERNAL_STORAGE: granted=true' not in p.sh('dumpsys package ' + APP): p.allow()
    p.see(T('save.share'), 2700)  # the same button, so no swiping; an emulator draws a 3D film's pictures without a graphics chip
    p.shot(tag + 'saved'); files = p.sh('ls -l /sdcard/Movies/Ververoo/'); p.say('gallery: ' + files)
    if '.mp4' not in files: raise Broken('no video in the gallery')
    sheet = lambda n: APP not in n.pkg and n.text
    for again in (1, 0):  # the page may still have been rolling under the tap
        p.press(T('save.share'), scroll=True)
        try: p.see(sheet, 30, 'the share sheet'); break
        except Broken:
            if not again: raise
    time.sleep(1); p.shot(tag + 'save-share'); p.home_again()


def record(p, who, tag):
    turn = 0
    while True:
        p.see(lambda n: n.text in [T('gate.go', w) for w in who] + [T('premiere.go'), T('card.record.now'), T('card.record')], 40, 'the next turn or the film')
        nodes = p.nodes(); go = [w for w in who if p.find(nodes, T('gate.go', w))]
        if go: p.shot(tag + 'gate') if turn == 0 else None; p.press(T('gate.go', go[0]))
        elif p.find(nodes, T('premiere.go')): return p.say('%d parts recorded' % turn)
        go = lambda n: n.text in (T('card.record.now'), T('card.record')); p.see(go, 20, 'the role')  # the film is watched only once a round
        if turn == 0: p.shot(tag + 'role')
        if turn == 0 and not tag:
            p.press(T('card.watch')); time.sleep(3); p.loud(True, 'the film before recording', 30); p.shot('watch'); p.press(T('tape.skip'))
        else: p.press(go, what='recording')
        time.sleep(1)
        if turn == 0 and p.sh('dumpsys package %s | grep "RECORD_AUDIO: granted=true"' % APP) == '': p.press(T('mic.allow')); p.allow()
        if turn == 0: p.shot(tag + 'count')
        time.sleep(5)
        if turn == 0: p.shot(tag + 'tape')
        p.see(T('review.send'), 90)
        if turn == 0: p.shot(tag + 'review')
        if turn == 1 and not tag:
            p.press(T('review.fx'), scroll=True); p.see(T('booth.pause')); time.sleep(5); p.loud(True, 'the booth, without a press'); p.press(T('fx.robot'), scroll=True); p.press(T('fx.giant'), scroll=True); time.sleep(2); p.loud(True, 'the booth after changing effects'); p.shot('booth')
            p.press(T('booth.mix')); p.swipe(False); p.press(T('fx.echo'), scroll=True); time.sleep(1); p.shot('booth-mix')
            p.press(T('booth.pause')); p.see(T('booth.play')); p.loud(False, 'the booth switched off'); p.press(T('booth.play')); p.see(T('booth.pause')); p.press(T('booth.done')); p.see(T('review.fx.n', 2), scroll=True); p.shot('review-with-effects')
        p.press(T('review.send')); turn += 1; p.gone(T('review.send'))


def vote(p, who, tag):
    for i in range(len(who)):
        p.see(lambda n: n.text in (T('vote.pick'), T('results.final')), 20, 'the vote')
        if not p.has(T('vote.pick')): return
        own = p.find(p.nodes(), T('vote.you'))
        cards = [n for n in p.find(p.nodes(), lambda n: n.text in who) if all(abs(n.y - o.y) > (o.b - o.t) * 2 for o in own)]
        if i == 0 and p.has(T('vote.hear')): p.press(T('vote.hear')); time.sleep(1.5); p.shot(tag + 'vote-hear'); p.see(T('vote.hear'), 60)  # the card is made anew when the voice ends, and a tap at that very moment is lost
        p.tap(cards[0].x, cards[0].y); n = p.see(T('vote.go', cards[0].text))
        if i == 0: p.shot(tag + 'vote')
        p.tap(n.x, n.y); time.sleep(0.5)


def game(p):
    who = ['Mira', 'Jonas', 'Tilly']
    names(p, who); rules(p, T('scenes.nobody.title')); play(p, who)  # acted in 3D
    p.press(T('final.watch'), scroll=True); time.sleep(6); p.shot('replay'); p.press(T('cinema.skip'), 30); p.see(T('premiere.again')); p.back(); p.see(T('final.again')); p.home()


def shop(p):
    """The store version, once the two free rounds are used up: one in the game before, one here. An emulator has no Bazaar to pay with."""
    who = ['Mira', 'Jonas', 'Tilly']
    names(p, who); rules(p, T('scenes.lift.title')); play(p, who, 'second-'); p.press(T('final.again')); p.see(T('lobby.start')); p.home()
    p.press(T('home.play')); p.press(T('lobby.start')); p.see(T('shop.over')); p.shot('shop')
    p.press(T('shop.restore'), scroll=True); p.see(T('shop.noBazaar'), 40, scroll=True); p.shot('shop-no-bazaar'); p.home()


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument('--serial'); a.add_argument('--apk'); a.add_argument('--fresh', action='store_true'); a.add_argument('--bazaar', action='store_true'); a.add_argument('--persian', action='store_true'); a.add_argument('--video'); a.add_argument('--only', default='')
    a.add_argument('--out', default=os.path.join(ROOT, 'build', 'phone')); o = a.parse_args()
    p = Phone(o.serial, o.out); p.say('%s, API %d, %dx%d' % (p.sh('getprop ro.product.model'), p.api, p.w, p.h))
    if o.apk: p.adb('install', '-r', o.apk, timeout=300)
    if o.fresh: p.sh('pm clear ' + APP)
    p.sh('input keyevent 224'); p.sh('wm dismiss-keyguard'); p.adb('logcat', '-c', check=False)
    p.sh('am force-stop ' + APP)
    parts = [('home', home), ('sound', sound), ('settings', settings), ('films', films), ('room', room), ('game', game)] + ([('shop', shop)] if BAZAAR else [])
    if o.video: parts[3:3] = [('video', lambda q: video(q, o.video)), ('own', own)]
    bad = []
    for name, part in parts:
        if o.only and name not in o.only.split(','): continue
        p.say('== ' + name)
        try:
            try: p.start()
            except Broken as e:  # Android 14's emulator, drawing the very first picture without a graphics chip, can stand still for longer than Android waits
                if 'ANR in' not in str(e): raise
                p.say('stood still at the start, once more: %s' % e); stuck(p); p.adb('logcat', '-c', check=False); p.sh('am force-stop ' + APP); p.start()
            part(p); p.health(); p.memory(); p.say('PASS ' + name)
        except (Broken, subprocess.TimeoutExpired, IndexError) as e:
            bad.append(name); p.say('FAIL %s: %s' % (name, e))
            for f in (lambda: p.shot('failed-' + name), lambda: last_words(p)):
                try: f()
                except Exception as e2: p.say(str(e2)[:300])
            keep_log(p, name); p.adb('logcat', '-c', check=False); p.sh('am force-stop ' + APP)
            p.sh('am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS')  # Android 8 leaves "has stopped" in front of the next part
    if p.fetches and not o.fresh:
        try: p.start(); p.fetching(True)
        except (Broken, subprocess.TimeoutExpired) as e: p.say('the switch for updates is still off: %s' % e)
    keep_log(p, 'end')
    p.say('RESULT ' + ('all parts passed' if not bad else 'failed: ' + ', '.join(bad))); sys.exit(1 if bad else 0)


def stuck(p):
    """What the main thread waited for, on an emulator that lets us look."""
    p.adb('root', check=False); p.adb('wait-for-device', timeout=60)
    print('\n'.join('    ' + l[:200] for l in p.sh("cat $(ls -t /data/anr/anr_* | head -1) | sed -n '/^\"main\"/,/^$/p;/^\"RenderThread\"/,/^$/p' | head -70").splitlines()), flush=True)


def last_words(p):
    pid = p.pid(); log = p.adb('logcat', '-d', '-v', 'time', check=False, timeout=60).decode('utf-8', 'replace').splitlines()
    mine = [l for l in log if '(%5s)' % pid in l] if pid else log
    print('\n'.join('    ' + l[:240] for l in mine[-40:] + [l for l in log if 'GL error' in l or 'GL_INVALID' in l][-5:]), flush=True)


def keep_log(p, name):
    with open(os.path.join(p.out, 'logcat-%s.txt' % name), 'wb') as f: f.write(p.adb('logcat', '-d', '-v', 'time', check=False))


if __name__ == '__main__': main()
