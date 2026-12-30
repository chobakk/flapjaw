#!/usr/bin/env python3
"""Takes the room out of a voice recording and leaves the player's own noises in.

    clean.py in.wav out.wav [--steps steps.npz]      any wav/flac; works at 48 kHz mono

Needs numpy, plus soundfile to read files (and scipy only for files that are not 48 kHz). Everything the phone has to do is in here, in
the order it has to be done; audio/Cleaning.kt and audio/CleanNet.kt are the same in Kotlin, and CleaningTest compares them. Lengths: H = 480 samples = 10 ms, N = 960 = one window, 481 frequencies 50 Hz apart.
Network: DeepFilterNet3 by Hendrik Schroeter, MIT or Apache-2.0, github.com/Rikorose/DeepFilterNet, models/DeepFilterNet3_onnx.tar.gz; clean-model.py packs its numbers."""
import os,sys,numpy as np
R=48000; H=480; N=960; F=481
HERE=os.path.dirname(os.path.abspath(__file__))
WINDOW=np.sin(np.pi/2*np.sin(np.pi*(np.arange(N)+.5)/N)**2)
BANDS=[2]*13+[5,5,7,7,8,10,12,13,15,18,20,24,28,31,37,42,50,56,67] # how many of the 481 frequencies go into each of the 32 bands; checked below
def ramp(v,a,b): return np.clip((v-a)/(b-a),0,1)
def dB(p): return 10*np.log10(p+1e-14)

# ---- 1. level: the network deletes quiet voices, so lift by whole steps of 12 dB (times 4) until the loud 20 ms frames reach -12 dBFS; with less, a soft line in the same take as a shout 26 dB louder is gone
def lift(x):
    e=np.sqrt((x[:len(x)//N*N].reshape(-1,N)**2).mean(1)); s=np.sort(e); top=s[len(s)-1-min(10,len(s)//10)] if len(s) else 0
    k=1.
    while k<256 and top*k<10**(-12/20): k*=4
    return k
# ---- 2. spectrum. Frame t is centred on sample 480 t; n//480+3 frames
def stft(x):
    T=len(x)//H+3; z=np.zeros((T+1)*H); z[H:H+len(x)]=x; f=np.lib.stride_tricks.sliding_window_view(z,N)[::H]; return np.fft.rfft(f*WINDOW,axis=1)/N
def istft(S,n):
    f=np.fft.irfft(S*N,N,axis=1)*WINDOW; y=np.zeros((len(S)+1)*H)
    for t in range(len(S)): y[t*H:t*H+N]+=f[t]
    return y[H:H+n]
# ---- 3. what the network gets to see
class Norms:
    """Running means with a memory of a second. They start where the network's own training started them."""
    def __init__(s): s.band=np.linspace(-60,-90,32); s.size=np.linspace(.001,.0001,96)
EDGE=np.r_[0,np.cumsum(BANDS)]
def features(S,norms):
    P=np.abs(S)**2; E=np.empty((len(S),32)); U=np.empty((len(S),2,96)); c=np.r_[np.zeros((1,len(S))),np.cumsum(P,1).T].T
    e=10*np.log10((c[:,EDGE[1:]]-c[:,EDGE[:-1]])/np.array(BANDS)+1e-10); m=np.abs(S[:,:96])
    for t in range(len(S)):
        norms.band=.99*norms.band+.01*e[t]; E[t]=(e[t]-norms.band)/40; norms.size=.99*norms.size+.01*m[t]; u=S[t,:96]/np.sqrt(norms.size); U[t]=u.real,u.imag
    return E,U
# ---- 4. the network. Arrays are [time, channel, frequency]; time never mixes except in the 3-, 3- and 5-frame filters (looking back) and the GRUs
def sigmoid(x): return 1/(1+np.exp(-x))
def relu(x): return np.maximum(x,0)
class Net:
    def __init__(s,path=None):
        raw=open(path or HERE+'/../app/src/main/assets/clean/model.bin','rb').read(); assert raw[:4]==bytes.fromhex('464A4331'); v=np.frombuffer(raw[4:],'<f2').astype(np.float64); at=0
        def r(*shape):
            nonlocal at; n=int(np.prod(shape)); a=v[at:at+n].reshape(shape); at+=n; return a
        sep=lambda ch=64:(r(ch,3),r(ch,ch),r(ch)) # one 3-wide filter per channel, then a mix of the channels, then a bias
        gru=lambda:(r(768,256),r(768,256),r(1536))
        s.erb0=(r(64,3,3),r(64)); s.erb1,s.erb2,s.erb3=sep(),sep(),sep()
        s.df0=(r(64,3,3),r(64,64),r(64)); s.df1=sep(); s.df_emb=r(32,96,16)
        s.in1=r(16,32,16); s.gru1=gru(); s.out1=r(16,16,32)
        s.in2=r(16,32,16); s.gru2=[gru(),gru()]; s.out2=r(16,16,32)
        s.p3=(r(64),r(64)); s.t3=sep(); s.p2=(r(64),r(64)); s.t2=sep(); s.p1=(r(64),r(64)); s.t1=sep(); s.p0=(r(64),r(64)); s.last=(r(64,3),r(1))
        s.in3=r(8,64,32); s.gru3=[gru(),gru()]; s.skip=r(16,32,16); s.dfp=(r(10,32,5),r(10,10),r(10)); s.out3=r(16,16,60); assert at==len(v)
        s.reset()
    def reset(s): s.h=[np.zeros(256) for _ in range(5)]
    @staticmethod
    def group(w,x): g,i,o=w.shape; return np.einsum('tgi,gio->tgo',x.reshape(len(x),g,i),w).reshape(len(x),g*o)
    @staticmethod
    def back(x,k): return np.concatenate([np.zeros((k,)+x.shape[1:]),x]) # silence before the beginning
    @staticmethod
    def side(x): return np.pad(x,((0,0),(0,0),(1,1)))
    def three(s,x,w,stride=1): z=s.side(x); n=x.shape[2]; return sum(z[:,:,k:k+n:stride]*w[None,:,k,None] for k in range(3))
    def sep(s,x,c,stride=1): return relu(np.einsum('oi,tif->tof',c[1],s.three(x,c[0],stride))+c[2][None,:,None])
    def up(s,x,c):
        """Twice the frequencies: value f lands on 2f-1, 2f and 2f+1 with the three weights."""
        T,C,n=x.shape; y=np.zeros((T,C,2*n+2))
        for k in range(3): y[:,:,k:k+2*n:2]+=x*c[0][None,:,k,None]
        return relu(np.einsum('oi,tif->tof',c[1],y[:,:,1:2*n+1])+c[2][None,:,None])
    def gru(s,x,g,i):
        """Order in the weights: update z, reset r, new value. ONNX's GRU with linear_before_reset = 1, which is PyTorch's."""
        W,U,b=g; a=x@W.T+b[:768]; h=s.h[i]; o=np.empty((len(x),256)); Uz,Ur,Un=U[:256],U[256:512],U[512:]; bz,br,bn=b[768:1024],b[1024:1280],b[1280:]
        for t in range(len(x)):
            z=sigmoid(a[t,:256]+Uz@h+bz); r=sigmoid(a[t,256:512]+Ur@h+br); n=np.tanh(a[t,512:]+r*(Un@h+bn)); h=(1-z)*n+z*h; o[t]=h
        s.h[i]=h; return o
    def run(s,E,U):
        """32 gains and 96 x 5 complex filter taps per frame. The filters look two frames ahead, so E and U come in two frames early (see enhance)."""
        z=s.back(s.side(E[:,None]),2); T=len(E)
        e0=relu(sum(np.einsum('c,tf->tcf',s.erb0[0][:,j,k],z[j:j+T,0,k:k+32]) for j in range(3) for k in range(3))+s.erb0[1][None,:,None])
        e1=s.sep(e0,s.erb1,2); e2=s.sep(e1,s.erb2,2); e3=s.sep(e2,s.erb3) # 16, 8, 8 wide
        z=s.back(s.side(U),2); y=np.empty((T,64,96)) # channels 0-31 from the real part, 32-63 from the imaginary one
        for p in (0,1): w=s.df0[0][32*p:32*p+32]; y[:,32*p:32*p+32]=sum(np.einsum('c,tf->tcf',w[:,j,k],z[j:j+T,p,k:k+96]) for j in range(3) for k in range(3))
        c0=relu(np.einsum('oi,tif->tof',s.df0[1],y)+s.df0[2][None,:,None]); c1=s.sep(c0,s.df1,2)
        flat=lambda x:x.transpose(0,2,1).reshape(T,-1) # frequency by frequency, 64 channels each
        emb=flat(e3)+relu(s.group(s.df_emb,flat(c1))); emb=relu(s.group(s.out1,s.gru(relu(s.group(s.in1,emb)),s.gru1,0)))
        d=relu(s.group(s.in2,emb)); d=s.gru(s.gru(d,s.gru2[0],1),s.gru2[1],2); d=relu(s.group(s.out2,d)).reshape(T,8,64).transpose(0,2,1)
        path=lambda e,p:relu(e*p[0][None,:,None]+p[1][None,:,None])
        d=s.sep(path(e3,s.p3)+d,s.t3); d=s.up(path(e2,s.p2)+d,s.t2); d=s.up(path(e1,s.p1)+d,s.t1); d=path(e0,s.p0)+d
        m=sigmoid(s.three(d,s.last[0]).sum(1)+s.last[1][0])
        q=relu(s.group(s.in3,emb)); q=s.gru(s.gru(q,s.gru3[0],3),s.gru3[1],4)+s.group(s.skip,emb); q=np.tanh(s.group(s.out3,q)).reshape(T,96,10)
        z=s.back(c0,4); w=s.dfp[0]; a=np.stack([sum(np.einsum('i,tif->tf',w[o,:,j],z[j:j+T,32*(o//5):32*(o//5)+32]) for j in range(5)) for o in range(10)],1)
        a=relu(np.einsum('oi,tif->tof',s.dfp[1],a)+s.dfp[2][None,:,None]).transpose(0,2,1); c=(q+a).reshape(T,96,5,2); return m,c[...,0]+1j*c[...,1]
WARM=300
def enhance(S,net,steps=None):
    """The first three seconds go through twice: the first time only so that the running means and the GRUs know the room."""
    w=min(WARM,len(S)-1); S=np.concatenate([S[1:w+1],S]); T=len(S)
    E,U=features(S,Norms()); net.reset(); ahead=lambda x:np.concatenate([x[2:],np.zeros((2,)+x.shape[1:])]); m,c=net.run(ahead(E),ahead(U))
    if steps is not None: steps.update(bands_seen=E,bins_seen=U,band_gains=m,taps=c) # with the doubled frames in front
    Y=S*np.repeat(m,BANDS,axis=1); z=np.concatenate([np.zeros((2,96)),S[:,:96],np.zeros((2,96))]); Y[:,:96]=sum(z[k:k+T]*c[:,:,k] for k in range(5)); return Y[w:]
# ---- 5. classical noise gain: takes steady noise only, so whatever happens suddenly stays. Minimum statistics and log-MMSE
def e1(v):
    """Exponential integral, Abramowitz and Stegun 5.1.53 and 5.1.56."""
    a=-np.log(v)-.57721566+v*(.99999193+v*(-.24991055+v*(.05519968+v*(-.00976004+v*.00107857))))
    b=np.exp(-v)/v*(.2677737343+v*(8.6347608925+v*(18.0590169730+v*(8.5733287401+v))))/(3.9584969228+v*(21.0996530827+v*(25.6329561486+v*(9.5733223454+v)))); return np.where(v<=1,a,b)
def steady(P,n):
    """Power of the steady noise: 1.9 times the least smoothed power within 0.75 s either way, then averaged over the same stretch. Only frames wholly inside the take count."""
    T=len(P); a=1; b=max(a+1,min(T,n//H)); Z=np.empty_like(P); s=P[0]
    for t in range(T): s=.85*s+.15*P[t]; Z[t]=s
    M=np.empty_like(P); out=np.empty_like(P)
    for t in range(T): c=min(max(t,a),b-1); M[t]=Z[max(a,c-75):min(b,c+76)].min(0)
    c=np.r_[np.zeros((1,F)),np.cumsum(M,0)]
    for t in range(T): i,j=max(0,t-75),min(T,t+76); out[t]=1.9*(c[j]-c[i])/(j-i)
    return out
def lasting(L):
    """What sounds for less than eight seconds is the player holding a note, no noise: at most 6 dB over what stays for so long, by half seconds."""
    q=L[::50]; n=len(q); w=min(16,n-1); e=np.array([q[i:i+w+1].min(0) for i in range(n-w)]); return np.minimum(L,4*np.repeat([e[max(0,i-w):i+1].max(0) for i in range(n)],50,axis=0)[:len(L)])
def classical(P,L):
    G=np.empty_like(P); g=np.ones(F); post=np.ones(F)
    for t in range(len(P)):
        new=np.minimum(P[t]/L[t],1e3); xi=np.maximum(.98*g*g*post+.02*np.maximum(new-1,0),10**-2.5); w=xi/(1+xi); g=np.minimum(w*np.exp(.5*e1(np.maximum(w*new,1e-6))),1); post=new; G[t]=np.maximum(g,10**(-18/20))
    return G
# ---- 6. echo of the room: how long it rings, and what of now is still the sound of 50 ms ago
def ringing(P):
    """Seconds the room rings by, too short by about a third but true in order: dry takes stay under 0.19, rooms with an echo lie above 0.23. Also how many falls of the sound that rests on."""
    out=[]
    for a in range(8,192,24):
        e=dB(P[:,a:a+24].sum(1)); s=np.sort(e); top=s[int(.95*(len(s)-1))]; low=s[int(.05*(len(s)-1))]
        for t in range(3,len(e)-8):
            z=e[t:t+8]
            if z[0]>top-25 and z[7]>low+6 and z[0]-z[7]>4 and (z[1:]-z[:-1]<1).all():
                k=(z*(np.arange(8)-3.5)).sum()/42; r=z-z.mean()-k*(np.arange(8)-3.5)
                if (r*r).mean()<2.25: out.append(k)
    return (-.6/sorted(out)[int(.1*(len(out)-1))] if out else .1),len(out)
def echo(P,sec):
    d=.6*10**(-.3/sec); G=np.ones_like(P); Z=np.empty_like(P); s=P[0]
    for t in range(len(P)): s=.6*s+.4*P[t]; Z[t]=s
    G[5:]=np.maximum(1-np.sqrt(np.minimum(d*Z[:-5]/P[5:],1)),10**(-4/20)); return G
# ---- 7. bring back what the network took although it was loud and near: lines it turned down, and what is no speech
def loudness(P): return dB(P[:,4:241].sum(1)) # 200 Hz to 12 kHz
def around(v,k,f): return np.array([f(v[max(0,t-k):t+k+1]) for t in range(len(v))])
def marks(c): s=np.sort(c); return s[len(s)-1-min(10,len(s)//10)],s[int(.15*(len(s)-1))]
def makeup(c,y):
    """How many dB the loud frames within half a second have lost, at most 6, the loudest counting most."""
    top,ground=marks(c); w=10**((c-top)/10)*ramp(c-top,-20,-12)*ramp(c-ground,20,30); return around(w*np.clip(c-y,0,6),50,np.sum)/np.maximum(around(w,50,np.sum),1e-9)
def back(c,y,room):
    top,ground=marks(c); p=ramp(c-top,-20+8*room,-12+6*room)*ramp(c-ground,20,30)*ramp(c-y,5,10); return around(around(p,3,np.max),2,np.mean)

def clean(x,net=None,steps=None):
    """x: samples -1..1 at 48 kHz. Same length back."""
    x=np.asarray(x,np.float64); n=len(x)
    if n<N: return x
    net=net or Net(); k=lift(x); S=stft(x*k); y=istft(enhance(S,net,steps),n)       # this much can run while the player still records
    Y=stft(y); P=np.abs(S)**2+1e-16; L=steady(P,n); sec,falls=ringing(P*classical(P,L)**2); G=classical(P,lasting(L)); room=float(ramp(sec,.19,.24)*ramp(falls,60,120))
    g=1-room+room*echo(P,min(1.,1.45*sec)) if room>0 else np.ones_like(P)
    C=S*G*g; Y=Y*g; c=loudness(np.abs(C)**2); q=loudness(np.abs(Y)**2); up=makeup(c,q); Y*=10**(up/20)[:,None]; p=back(c,q+up,room); out=istft(Y+p[:,None]*(C-Y),n)/k
    if steps is not None: steps.update(lift=k,spectrum=S,network=y,noise_gain=G,ringing=sec,falls=falls,room=room,echo_gain=g,loud_mix=c,loud_net=q,makeup=up,back=p,out=out)
    return out
assert sum(BANDS)==F and len(BANDS)==32
if __name__=='__main__':
    import soundfile as sf
    a=[v for v in sys.argv[1:] if not v.startswith('--')]; x,r=sf.read(a[0],always_2d=True); x=x.mean(1)
    if r!=R: from scipy.signal import resample_poly; g=np.gcd(r,R); x=resample_poly(x,R//g,r//g)
    st={}; y=clean(x,steps=st); sf.write(a[1],np.clip(np.round(y*32768),-32768,32767).astype(np.int16),R,subtype='PCM_16')
    if '--steps' in sys.argv: np.savez(a[2],**st)
    print(f"lifted {20*np.log10(st['lift']):.0f} dB, room rings {st['ringing']:.2f} s (echo removal {100*st['room']:.0f} %), brought back in {100*(st['back']>.5).mean():.0f} % of the time")
