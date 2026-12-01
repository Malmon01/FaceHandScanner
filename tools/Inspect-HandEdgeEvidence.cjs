// Offline inspection only: reproduces the current sampler on the archived upright pixels.
const fs = require('node:fs');
const path = require('node:path');
const {execFileSync} = require('node:child_process');
const folder = path.resolve(process.argv[2]);
const meta = JSON.parse(fs.readFileSync(path.join(folder,'still.json'),'utf8').replace(/^\uFEFF/,''));
const width=meta.sourceWidth, height=meta.sourceHeight;
const pixels=execFileSync('ffmpeg',['-hide_banner','-loglevel','error','-i',path.join(folder,'still_original.png'),'-f','rawvideo','-pix_fmt','rgba','-'],{maxBuffer:width*height*4+4096});
const points=meta.raw.hands[0].landmarks.map(p=>[Math.fround(Math.fround(p[0])*width),Math.fround(Math.fround(p[1])*height)]);
const step=Math.min(width,height)/480;
const palmWidth=Math.hypot(points[17][0]-points[5][0],points[17][1]-points[5][1]);
const radius=Math.max(8,Math.min(48,Math.trunc(palmWidth/step*.22)));
const halo=Number(process.argv[3]||0);
if(!Number.isInteger(halo)||halo<0||halo>8)throw new Error('halo must be 0..8');
function gray(x,y) {
  if(x<0||y<0||x>=width-1||y>=height-1) return NaN;
  const ix=Math.floor(x),iy=Math.floor(y),fx=x-ix,fy=y-iy;
  function at(a,b) {const i=(b*width+a)*4;return .299*pixels[i]+.587*pixels[i+1]+.114*pixels[i+2];}
  return (at(ix,iy)*(1-fx)+at(ix+1,iy)*fx)*(1-fy)+(at(ix,iy+1)*(1-fx)+at(ix+1,iy+1)*fx)*fy;
}
const weights=[1,4,6,4,1];
const fingers=[6,10,14,18].map((pip,index)=>{
  const a=points[pip],b=points[pip+1],dx=b[0]-a[0],dy=b[1]-a[1],len=Math.hypot(dx,dy);
  const ax=dx/len,ay=dy/len,cx=(a[0]+b[0])/2,cy=(a[1]+b[1])/2;
  const profile=Array.from({length:(radius+halo)*2+1},(_,i)=>{
    const offset=(i-radius-halo)*step;
    let sum=0;for(let shift=-2;shift<=2;shift++)sum+=gray(cx-ay*offset+ax*shift*step,cy+ax*offset+ay*shift*step);
    return sum/5;
  });
  const smooth=profile.map((_,i)=>weights.reduce((s,w,k)=>s+w*profile[Math.max(0,Math.min(profile.length-1,i+k-2))],0)/16);
  const gradient=profile.map((_,i)=>i>0&&i<profile.length-1?Math.abs(smooth[i+1]-smooth[i-1])/2:0);
  function bounds(i){let l=i,r=i;while(l>0&&gradient[l-1]>=gradient[i]*.5)l--;while(r<gradient.length-1&&gradient[r+1]>=gradient[i]*.5)r++;return [l,r];}
  const candidates=gradient.map((s,i)=>({i,strength:s,bounds:bounds(i)})).filter(p=>p.i>=halo+3&&p.i<profile.length-halo-3&&Math.abs(p.i-radius-halo)>=3).sort((a,b)=>b.strength-a.strength);
  return {name:['index','middle','ring','little'][index],radius,step,center:[cx,cy],cross:[-ay,ax],
    strongest:candidates[0],localPeaks:candidates.filter(p=>gradient[p.i]>=gradient[p.i-1]&&gradient[p.i]>=gradient[p.i+1]),profile,smooth,gradient};
});
const report={source:path.basename(folder),width,height,palmWidth,radius,halo,step,fingers};
fs.writeFileSync(path.join(folder,`offline-edge-profiles-halo${halo}.json`),JSON.stringify(report,null,2));
console.log(JSON.stringify(fingers.map(({name,radius,strongest,localPeaks})=>({name,radius,strongest,localPeaks})),null,2));
