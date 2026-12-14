const wave = document.querySelector('#wave')
for (let i = 0; i < 27; i++) {
  const bar = document.createElement('i')
  bar.style.height = (12 + 80 * Math.abs(Math.sin(i * 4)) * Math.sin(i * Math.PI / 27)) + '%'
  bar.style.animationDelay = -i * 0.17 + 's'
  wave.append(bar)
}

const dialog = document.querySelector('#session')
const film = document.querySelector('#film')
const video = film.querySelector('video')
document.querySelector('#watch').onclick = () => {
  film.showModal()
  video.play().catch(() => {
    // Native controls allow a manual start if autoplay is blocked.
  })
}
film.addEventListener('close', () => video.pause())

for (const modal of [dialog, film]) {
  modal.addEventListener('click', event => {
    if (event.target !== modal) return
    const box = modal.getBoundingClientRect()
    if (event.clientX < box.left || event.clientX > box.right ||
        event.clientY < box.top || event.clientY > box.bottom) modal.close()
  })
}

const signal = document.querySelector('.signal')
for (const height of [6,16,32,21,47,74,52,30,48,65,73,46,35,47,68,77,43,34,54,70,48,28,45,66,37,20,30,13,5]) {
  const bar = document.createElement('i')
  bar.style.height = height + '%'
  bar.style.setProperty("--lag", signal.childElementCount * 17 + "ms")
  signal.append(bar)
}

const moments = [
  [43, 'Slow down a little.', 'You jumped from 135 to 178 words per minute. Pause before you explain what your project achieved.'],
  [58, 'Did you need “matlab” here?', 'You said “matlab” twice before describing the result. Try the sentence without it. Keep it if it helps explain your point.'],
  [72, 'Settle back in your seat.', 'You leaned closer to the camera for several seconds. Return to your starting position and try the closing line again.']
]
const track = document.querySelector('#track')
const cues = [...document.querySelectorAll('.cues button')]
for (let i = 0; i < 90; i++) {
  const bar = document.createElement('i')
  bar.style.height = (8 + Math.abs(Math.cos(i * 4.3)) * (30 + 58 * Math.cos(i * .17)**2)) + '%'
  track.append(bar)
}
function chooseMoment(index) {
  const [second, title, detail] = moments[index]
  cues.forEach((button, i) => button.setAttribute('aria-pressed', String(index === i)))
  track.style.setProperty('--position', second / 90 * 100 + '%')
  Array.from(track.children).forEach((bar, i) => bar.classList.toggle('active', Math.abs(i - second) < 6))
  document.querySelector('#feedback h3').textContent = title
  document.querySelector('#feedback p').textContent = detail
}
cues.forEach((button, i) => button.addEventListener('click', () => chooseMoment(i)))
chooseMoment(0)

// A scripted rehearsal. No media capture or upload.
const screenView = document.querySelector('#screen')
const prompts = ['Tell me about yourself.', 'Explain your project. What did you find?', 'Pitch your idea in 90 seconds.']
let topic = 1
let camera = true
let elapsed = 0
let timer
let events
let selected = 0
const stamp = n => '0' + Math.floor(n/60) + ':' + String(n%60).padStart(2,'0')
function stop() {
  clearInterval(timer)
  timer = null
}
function renderScreen(html, name) {
  stop()
  screenView.className = name
  screenView.innerHTML = html
  screenView.scrollTop = 0
  screenView.focus({preventScroll:true})
}
function setup() {
  renderScreen(`
    <img src="favicon.svg" alt="" width="42" height="42">
    <h2>Choose a<br><em>practice.</em></h2>
    <div class="topics">${['Interview','Viva','Pitch'].map((t,i)=>`<button data-topic="${i}" aria-pressed="${i===topic}">${t}<small>90 sec</small></button>`).join('')}</div>
    <label><input type="checkbox" ${camera?'checked':''}> Include posture cues</label>
    <p>Simulated examples only. Your camera and microphone stay off.</p>
    <button class="gold" data-do="begin">Start practice →</button>`, 'setup')
}
function rehearsal(start=0) {
  elapsed=start
  events = [[0,'Find your starting position',camera?'Sit comfortably at eye level.':'Audio only · Take a breath.'],[8,'Keep this pace','135 words per minute'],...moments.slice(0,camera?3:2),[82,'Finish your thought','Leave a beat after your last word.']]
  if(!camera) events[0][1]='Ready to speak?'
  renderScreen(`
    <div class="prompt">${prompts[topic]}</div>
    <div class="livepanel">
    <div class="clock"><time></time><span>6× demo</span></div>
    <progress max="90" value="0" aria-label="Session time"></progress>
    <h3 aria-live="polite"></h3><p></p>
    <div class="controls"><button data-do="pause">Pause</button><button data-do="next">Next cue →</button></div>
    <button class="gold" data-do="review">End &amp; review</button></div>`,camera?'live':'live audio')
  tick()
  resume()
}
function tick() {
  const current=events.filter(e=>e[0]<=elapsed).at(-1)
  screenView.querySelector('time').textContent=stamp(elapsed)+' / 01:30'
  screenView.querySelector('progress').value=elapsed
  const heading=screenView.querySelector('h3')
  if(heading.textContent!==current[1]){
    heading.textContent=current[1]
    screenView.querySelector('p').textContent=({43:'178 wpm · Pause before the result.',58:'Review this word in context.',72:'Return to your starting position.'})[current[0]]||current[2]
  }
}
function resume(){
  stop()
  timer=setInterval(()=>{
    elapsed++
    if(elapsed>=90) review()
    else tick()
  },1000/6)
}
function review(index=0){
  const seen=moments.slice(0,camera?3:2).filter(e=>e[0]<=elapsed)
  selected=index
  renderScreen(`<small>${stamp(elapsed)} &nbsp; / &nbsp; Sample results</small>
    <h2>Session <em>review</em></h2>
    ${seen.length?`<div class="results">${seen.map((e,i)=>`<button data-event="${i}" aria-pressed="${i===index}">${stamp(e[0])} &nbsp; ${['Pace','Fillers','Posture'][i]}</button>`).join('')}</div>
    <p aria-live="polite">${seen[selected][2]}</p>
    <button class="gold" data-do="retry">Retry this moment ↻</button>`:'<p>You stopped before the first coaching moment. Try “Next cue” to skip ahead.</p><button class="gold" data-do="begin">Try again ↻</button>'}
    <button data-do="reset">New practice</button>`,'review')
}
screenView.addEventListener('change',e=>{camera=e.target.checked})
screenView.addEventListener('click',e=>{
  const button=e.target.closest('button')
  if(!button) return
  const data=button.dataset
  if(data.topic!==undefined||data.event!==undefined){
    button.parentElement.querySelectorAll('button').forEach(b=>b.setAttribute('aria-pressed',String(b===button)))
    if(data.topic!==undefined) topic=Number(data.topic)
    else {
      selected=Number(data.event)
      screenView.querySelector('p').textContent=moments[selected][2]
    }
    return
  }
  switch(data.do){
    case 'begin': rehearsal(); break
    case 'pause':
      if(timer) stop()
      else resume()
      button.textContent=timer?'Pause':'Resume'
      break
    case 'next': {
      const next=events.find(e=>e[0]>elapsed)
      if(!next) {elapsed=90;review();break}
      elapsed=next[0]
      tick()
      break
    }
    case 'review': review();break
    case 'retry': drill();break
    case 'back': review(selected);break
    case 'show': screenView.querySelector('blockquote[hidden]').hidden=false; button.hidden=true;break
    case 'reset': setup();break
  }
})
document.querySelectorAll('.launch').forEach(b=>b.onclick=()=>{
  dialog.showModal()
  setup()
})
document.querySelector('#exit').onclick=()=>dialog.close()
dialog.addEventListener('close',stop)

const motion=matchMedia('(prefers-reduced-motion: no-preference)')
const reveal=new IntersectionObserver(entries=>{
  for (const entry of entries) if(entry.isIntersecting){
    entry.target.classList.add('in-view')
    reveal.unobserve(entry.target)
  }
})
document.querySelectorAll('article,.study,.engineering>div,.goals div,.proof h3,#features h2,#updates h2').forEach((el,i)=>{
  el.style.setProperty('--delay',(i%3)*65+'ms')
  reveal.observe(el)
})
const progress=document.querySelector('#progress')
const stage=document.querySelector('.stage')
let frame=0
function paintScroll(){
  frame=0
  const fraction=scrollY/Math.max(1,document.documentElement.scrollHeight-innerHeight)
  progress.style.transform='scaleX('+fraction+')'
  const offset=motion.matches?Math.min(1,scrollY/innerHeight):0
  stage.style.setProperty('--shift',offset*52+'px')
  stage.style.setProperty('--turn',offset*10+'deg')
}
function requestPaint(){if(!frame) frame=requestAnimationFrame(paintScroll)}
addEventListener('scroll',requestPaint,{passive:true})
addEventListener('resize',requestPaint)
motion.addEventListener('change',requestPaint)
paintScroll()

function drill(){
  const lines=[
    ['Pause before the result.', 'We built a study group app.', 'By Friday, thirty students had joined.'],
    ['Try the sentence without the filler.', '“Matlab, we matched students by course.”', 'We matched students by course.'],
    ['Sit back and look at the camera.', 'Relax your shoulders. Say the closing line at your usual pace.', 'Now every new student can find a study partner.']
  ]
  const [title,first,last]=lines[selected]
  renderScreen(`<small>Practice drill &nbsp; / &nbsp; ${stamp(moments[selected][0])}</small>
    <h2>${title}</h2>
    <p>Read aloud at your own pace. This exercise doesn’t record you.</p>
    <blockquote>${first}</blockquote>
    <button class="gold" data-do="show">${['Pause, then continue','Show the shorter line','Show the closing line'][selected]} →</button>
    <blockquote hidden>${last}</blockquote>
    <button data-do="back">← Back to review</button>`,'drill')
}
