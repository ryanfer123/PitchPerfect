const wave = document.querySelector('#wave')
for (let i = 0; i < 27; i++) {
  const bar = document.createElement('i')
  bar.style.height = (12 + 80 * Math.abs(Math.sin(i * 4)) * Math.sin(i * Math.PI / 27)) + '%'
  bar.style.animationDelay = -i * 0.17 + 's'
  wave.append(bar)
}

const dialog = document.querySelector('#session')
const film = document.querySelector('#film')
const player = document.querySelector('#player')
for (const link of document.querySelectorAll('.watch')) {
  link.addEventListener('click', e => {
    if (e.ctrlKey || e.metaKey || e.shiftKey || e.altKey || !film.showModal) return
    e.preventDefault()
    stopSpeech()
    film.showModal()
    const frame = document.createElement('iframe')
    frame.title = 'PitchPerfect | iQOO Builders Cup submission'
    frame.referrerPolicy = 'strict-origin-when-cross-origin'
    frame.allow = 'autoplay; encrypted-media; picture-in-picture; fullscreen'
    frame.src = 'https://www.youtube-nocookie.com/embed/hpBizwIT4NI?autoplay=1&playsinline=1&rel=0'
    player.replaceChildren(frame)
  })
}
film.addEventListener('close', () => player.replaceChildren())

const examples = [
  ['We built a study group app and by Friday thirty students had joined.',
   'We built a study group app. By Friday, thirty students had joined.',
   'Pause before the result. Give the listener time to take in the number.'],
  ['We, um, matched students by course so they could, you know, study together.',
   'We matched students by course so they could study together.',
   'Drop “um” and “you know” here. The sentence still says exactly what you mean.'],
  ['We did a survey and built an app and students said it was hard to find a study partner.',
   'Students struggled to find a study partner. Our app matched them by course.',
   'Start with the problem. Then explain what you built to solve it.']
]
const skills = [...document.querySelectorAll('.skills button')]
const samples = [...document.querySelectorAll('.sample')]
const synth = window.speechSynthesis
const voiceStatus = document.querySelector('#voice')
const caption = voiceStatus.textContent
let skill = 0
let playing
let watchdog
function stopSpeech(message = caption) {
  clearTimeout(watchdog)
  voiceStatus.textContent = message
  if (!playing) return
  const button = playing
  playing = null
  button.classList.remove('playing')
  button.setAttribute('aria-label', 'Play ' + button.querySelector('b').textContent)
  synth.cancel()
}
function chooseSkill(index) {
  stopSpeech()
  skill = index
  skills.forEach((b,i) => b.setAttribute('aria-pressed', String(i === skill)))
  samples.forEach((b,i) => {
    b.querySelector('.line').textContent = examples[index][i]
    b.setAttribute('aria-label', 'Play ' + b.querySelector('b').textContent)
  })
  document.querySelector('#feedback').textContent = examples[index][2]
  if (!synth) voiceStatus.textContent = unavailable
}
const unavailable = 'Voice playback is unavailable here. Read the two examples aloud instead.'
skills.forEach((b,i) => b.onclick = () => chooseSkill(i))
chooseSkill(0)
samples.forEach((button, index) => {
  const sound = button.querySelector('.sound')
  for (let j = 0; j < 68; j++) {
    const bar = document.createElement('i')
    bar.style.height = (12 + Math.abs(Math.cos(j * 4.3)) * (26 + 59 * Math.cos(j * .17 + index)**2)) + '%'
    bar.style.animationDelay = -j * 0.14 + 's'
    sound.append(bar)
  }
  if (!synth) { button.disabled = true; return }
  button.onclick = () => {
    const same = playing === button
    stopSpeech()
    if (same) return
    const utterance = new SpeechSynthesisUtterance(examples[skill][index])
    utterance.lang = 'en-IN'
    const voice = synth.getVoices().find(v => /^en[-_]IN$/i.test(v.lang))
    if (voice) utterance.voice = voice
    utterance.rate = skill === 0 && index === 0 ? 1.26 : 0.94
    playing = button
    const name = button.querySelector('b').textContent
    button.setAttribute('aria-label', 'Stop ' + name)
    button.classList.add('playing')
    voiceStatus.textContent = 'Playing · ' + name
    const finish = msg => { if (playing === button && button.speech === utterance) stopSpeech(msg) }
    button.speech = utterance
    utterance.onend = () => finish()
    utterance.onerror = () => finish(unavailable)
    watchdog = setTimeout(() => finish(unavailable), 15000)
    synth.speak(utterance)
  }
})
window.addEventListener('pagehide', () => stopSpeech())

for (const modal of [dialog, film]) {
  modal.addEventListener('click', event => {
    if (event.target !== modal) return
    const box = modal.getBoundingClientRect()
    if (event.clientX < box.left || event.clientX > box.right ||
        event.clientY < box.top || event.clientY > box.bottom) modal.close()
  })
}

const moments = [
  [43, 'Slow down a little.', 'You jumped from 135 to 178 words per minute. Pause before you explain what your project achieved.'],
  [58, 'Did you need “matlab” here?', 'You said “matlab” twice before describing the result. Try the sentence without it. Keep it if it helps explain your point.'],
  [72, 'Settle back in your seat.', 'You leaned closer to the camera for several seconds. Return to your starting position and try the closing line again.']
]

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
  stopSpeech()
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
document.querySelectorAll('article,.compare,.split h2,.device').forEach((el,i)=>{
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
  stage.style.setProperty('--shift',offset*18+'px')
  stage.style.setProperty('--turn',offset*-5+'deg')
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
