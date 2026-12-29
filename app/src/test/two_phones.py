#!/usr/bin/env python3
"""Two phones on a make-believe hotspot (Linux, root). First ./build.sh test TwoPhonesTest, then run this from the checkout.

Each phone is a JVM in its own network namespace with a TAP interface called wlan0; this script is the air between them.
The host is the hotspot. The connection breaks for a while, and later the host gets another address.
"""
import ctypes, fcntl, glob, os, select, socket, struct, subprocess, sys, time

LIB = os.environ['FLAPJAW_LIB']
CLONE_NEWNET = 0x40000000

def tap(address):
    """A fresh namespace for this process with wlan0 up at the address; gives the other end of the cable."""
    if ctypes.CDLL(None, use_errno=True).unshare(CLONE_NEWNET): raise OSError(ctypes.get_errno(), 'unshare')
    fd = os.open('/dev/net/tun', os.O_RDWR)
    fcntl.ioctl(fd, 0x400454ca, struct.pack('16sH22x', b'wlan0', 0x1002))
    set_address('lo', '127.0.0.1', '255.0.0.0'); set_address('wlan0', address)
    return fd

def set_address(name, address, mask='255.255.255.0'):
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    def put(req, ip): fcntl.ioctl(s, req, struct.pack('16sHH4s8x', name.encode(), socket.AF_INET, 0, socket.inet_aton(ip)))
    put(0x8916, address); put(0x891c, mask)
    if name != 'lo': put(0x891a, address.rsplit('.', 1)[0] + '.255')
    fcntl.ioctl(s, 0x8914, struct.pack('16sH14x', name.encode(), 0x41))

def phone(address, env, moves=()):
    """Child process: the phone. Hands its cable to the parent, then changes its address at the given seconds."""
    a, b = socket.socketpair(socket.AF_UNIX, socket.SOCK_STREAM)
    out_r, out_w = os.pipe()
    if os.fork() == 0:
        fd = tap(address); socket.send_fds(a, [b'x'], [fd]); start = time.time()
        jars = lambda d: ':'.join(sorted(glob.glob(f'{LIB}/{d}/*.jar')))
        clean = {k: v for k, v in os.environ.items() if k not in ('JAVA_TOOL_OPTIONS', '_JAVA_OPTIONS')}
        cp = f'build/test:build/main:{LIB}/kotlin/kotlin-stdlib-2.1.21.jar:{jars("app")}:{LIB}/stubs:{jars("robo")}:{LIB}/aa35.jar'
        p = subprocess.Popen(['java', '-Xmx1g', '-Drobolectric.offline=true', f'-Drobolectric.dependency.dir={LIB}/offline', '-Drobolectric.usePreinstrumentedJars=true',
            '--add-opens=java.base/java.lang=ALL-UNNAMED', '--add-opens=java.base/java.util=ALL-UNNAMED', '-cp', cp, 'org.junit.runner.JUnitCore', 'com.flapjaw.game.play.TwoPhonesTest'],
            env={**clean, **env}, stdout=out_w, stderr=subprocess.STDOUT)
        for at, new in moves:
            time.sleep(max(0, start + at - time.time())); set_address('wlan0', new)
        os._exit(p.wait())
    os.close(out_w)
    return socket.recv_fds(b, 1, 1)[1][0], os.fdopen(out_r)

def main():
    begin = time.time(); lines = []
    host, said = phone('192.168.43.1', {'FLAPJAW_PHONE': 'host'}, [(110, '192.168.71.1')])
    cable = {}
    os.set_blocking(said.fileno(), False)
    say = lambda s: print(f'{time.time() - begin:6.1f}  {s}', flush=True)
    outputs = {said.fileno(): said}; buffers = {}; joined = None
    while outputs:
        now = time.time() - begin
        for fd in select.select(list(outputs) + list(cable), [], [], 0.2)[0]:
            if fd in cable:
                frame = os.read(fd, 2048)
                # No air between 5 and 30 seconds after joining.
                if joined is None or not 5 < now - joined < 30:
                    try: os.write(cable[fd], frame)
                    except OSError: pass
                continue
            data = os.read(fd, 65536)
            if not data: del outputs[fd]; continue
            *whole, buffers[fd] = (buffers.get(fd, '') + data.decode(errors='replace')).split('\n')
            for l in (w.lstrip('.') for w in whole): # JUnit's progress dots
                if l.startswith(('host:', 'guest:', 'OK', 'FAIL', 'Tests', 'java.', '1)')): say(l); lines.append(l)
                if l.startswith('host: room'):
                    guest, heard = phone('192.168.43.77', {'FLAPJAW_PHONE': 'guest', 'FLAPJAW_CODE': l.split()[2], 'FLAPJAW_SECONDS': '130'}, [(105, '192.168.71.77')])
                    cable.update({host: guest, guest: host}); outputs[heard.fileno()] = heard
                if l == 'guest: joined': joined = now; say('--- the air goes quiet in 5 s, for 25 s')
    ok = lines.count('host: guest in') >= 3 and 'guest: host left' in lines and any('now at 192.168.71.1' in l for l in lines)
    print('passed' if ok else 'FAILED'); sys.exit(not ok)

main()
