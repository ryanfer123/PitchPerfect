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
    pauseInterview()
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

// Illustrative copy only. There is no voice capture, scoring or generated audio.
const questions = [
  {
    topic: 'Project viva',
    prompt: 'What problem did your project solve?',
    parts: ['Students', 'missed the last bus,', 'so we built a live timetable.'],
    tips: ['A pause here draws attention to who had the problem. Try keeping “students missed the last bus” together instead.',
      'This separates the problem from your solution. Leave a beat before “so we built”.']
  },
  {
    topic: 'Placement interview',
    prompt: 'What did you contribute to the team?',
    parts: ['I tested the app on older phones', 'and found', 'a bug in the login screen.'],
    tips: ['Give your task a moment to land. Then tell the interviewer what you found.',
      'A pause after “found” builds suspense. For a direct answer, try keeping “found a bug” together.']
  },
  {
    topic: 'Class presentation',
    prompt: 'What did you learn from the survey?',
    parts: ['We expected longer library hours to matter most,', 'but students', 'wanted quieter study spaces.'],
    tips: ['Pause just before “but” to signal that the survey surprised you.',
      'This stresses “students”. To draw attention to the contrast, try a pause before “but” instead.']
  }
]
const answer = document.querySelector('#answer')
const feedback = document.querySelector('#feedback')
const instruction = feedback.textContent
let questionIndex = 0
function showQuestion(offset) {
  questionIndex = (questionIndex + offset + questions.length) % questions.length
  const question = questions[questionIndex]
  document.querySelector('#scenario').textContent = question.topic
  document.querySelector('#count').textContent = (questionIndex + 1) + ' / ' + questions.length
  document.querySelector('#question').textContent = question.prompt
  feedback.textContent = instruction
  answer.replaceChildren()
  question.parts.forEach((text, i) => {
    if (i) {
      const pause = document.createElement('button')
      pause.setAttribute('aria-label', 'Pause before “' + text + '”')
      pause.setAttribute('aria-pressed', 'false')
      pause.onclick = () => {
        const select = pause.getAttribute('aria-pressed') !== 'true'
        answer.querySelectorAll('button').forEach(b => b.setAttribute('aria-pressed', String(b === pause && select)))
        feedback.textContent = select ? question.tips[i-1] : instruction
      }
      answer.append(' ', pause, ' ')
    }
    answer.append(text)
  })
  if (offset && !matchMedia('(prefers-reduced-motion: reduce)').matches && answer.animate) {
    answer.animate([{opacity:0,transform:'translateX('+offset*12+'px)'},{opacity:1,transform:'translateX(0)'}],{duration:210,easing:'ease-out'})
  }
}
showQuestion(0)
document.querySelector('#prev').onclick = () => showQuestion(-1)
document.querySelector('#next').onclick = () => showQuestion(1)

for (const modal of [dialog, film]) {
  modal.addEventListener('click', event => {
    if (event.target !== modal) return
    const box = modal.getBoundingClientRect()
    if (event.clientX < box.left || event.clientX > box.right ||
        event.clientY < box.top || event.clientY > box.bottom) modal.close()
  })
}

// A self-guided exercise. Only the clock and selected questions live in memory.
const rounds = [
  {
    name: 'HR',
    questions: [
      ['Tell me about yourself and why you want this role.', 'Connect one thing you’ve done to one thing the role needs.'],
      ['Which experience best shows you’re ready for that responsibility?', 'Pick one example. Explain your part and what changed.']
    ],
    check: 'Did you connect a specific example to the job? Try again with the most relevant detail first.'
  },
  {
    name: 'Technical',
    questions: [
      ['Walk me through a technical decision you made on a project.', 'Explain the constraint, the alternatives and why you chose one.'],
      ['What would you change if ten times as many people used it?', 'Name the first bottleneck you’d check and how you’d test it.']
    ],
    check: 'Could a teammate explain your trade-off back to you? Include one drawback of your choice.'
  },
  {
    name: 'Behavioural',
    questions: [
      ['Tell me about a time you disagreed with a teammate.', 'Set the scene briefly. Spend most of your answer on what you did.'],
      ['What would your teammate say you could have done differently?', 'Describe their perspective and one thing you’d change next time.']
    ],
    check: 'Did you describe your own actions and what you learnt? Try again using one moment from the conversation.'
  }
]
const roundButtons = [...document.querySelectorAll('[data-round]')]
const timerControl = document.querySelector('#timer-control')
const advance = document.querySelector('#advance')
const clockRow = document.querySelector('.clock-row')
const timerStatus = document.querySelector('#timer-status')
const roundTime = 45000
let round = 0
let turn = 0
let left = roundTime
let endTime = 0
let intervalId = null

function paintTime() {
  document.querySelector('#remaining').textContent = '0:' + String(Math.ceil(left/1000)).padStart(2, '0')
  document.querySelector('#time-arc').style.strokeDashoffset = String(1-left/roundTime)
}
function stopClock(reset = false) {
  clearInterval(intervalId)
  intervalId = null
  if (reset) left = roundTime
  timerControl.textContent = !left ? 'Try again' : left === roundTime ? 'Start timer' : 'Resume'
  timerStatus.textContent = reset ? '' : left ? 'Timer paused' : 'Time is up. Finish your thought at your own pace.'
  clockRow.classList.toggle('finished', !left)
  paintTime()
}
function refreshClock() {
  left = Math.max(0, endTime - performance.now())
  if (!left) stopClock()
  else paintTime()
}
timerControl.onclick = () => {
  if (intervalId !== null) {
    refreshClock()
    stopClock()
    return
  }
  if (!left) stopClock(true)
  endTime = performance.now() + left
  intervalId = setInterval(refreshClock, 100)
  timerControl.textContent = 'Pause'
  timerStatus.textContent = 'Timer running'
}
document.querySelector('#restart').onclick = () => stopClock(true)
function showTurn() {
  stopClock(true)
  const item = rounds[round]
  const done = turn === item.questions.length
  const [prompt, cue] = done ? ['How did that feel?', item.check] : item.questions[turn]
  roundButtons.forEach((button,i) => button.setAttribute('aria-pressed', String(i===round)))
  document.querySelector('#round-name').textContent = item.name + ' interview'
  document.querySelector('#turn').textContent = done ? 'Self-check' : 'Question ' + (turn+1) + ' of 2'
  const heading = document.querySelector('#ask')
  heading.textContent = prompt
  document.querySelector('#cue').textContent = cue
  clockRow.hidden = done
  advance.firstChild.textContent = ['Ask a follow-up ', 'Show self-check ', 'Repeat this round '][turn]
  if (!matchMedia('(prefers-reduced-motion: reduce)').matches && heading.animate) {
    heading.animate([{opacity:.2,transform:'translateY(8px)'},{opacity:1,transform:'none'}],{duration:220,easing:'ease-out'})
  }
}
roundButtons.forEach((button,i) => button.onclick = () => {
  if (round === i) return
  round = i
  turn = 0
  showTurn()
})
advance.onclick = () => {
  turn = (turn + 1) % 3
  showTurn()
}
function pauseInterview() {
  if (intervalId !== null) {
    refreshClock()
    stopClock()
  }
}
document.addEventListener('visibilitychange', () => { if (document.hidden) pauseInterview() })
window.addEventListener('pagehide', pauseInterview)


const moments = [
  [43, 'Slow down a little.', 'Take a breath before the main point. Give the listener time to follow it.'],
  [58, 'Does “matlab” add meaning?', 'Try the line with and without “matlab”. Keep it if it helps explain your point.'],
  [72, 'Check your posture.', 'Settle into a comfortable position before your closing line.']
]

// A scripted rehearsal. No media capture or upload.
const screenView = document.querySelector('#screen')
const prompts = ['Tell me about yourself. Why this role?', 'Explain your project. What did you find?', 'Pitch your idea in 90 seconds.']
let topic = 0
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
    <button class="gold" data-do="begin">Start demo →</button>`, 'setup')
}
function rehearsal(start=0) {
  elapsed=start
  events = [[0,'Find your starting position',camera?'Sit comfortably at eye level.':'Take a breath before you begin.'],[8,'Start with one idea','Leave room for a pause.'],...moments.slice(0,camera?3:2),[82,'Finish your thought','Leave a beat after your last word.']]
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
    screenView.querySelector('p').textContent=({43:'Pause before the main point.',58:'Review this word in context.',72:'Relax your shoulders.'})[current[0]]||current[2]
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
  renderScreen(`<small>${stamp(elapsed)} &nbsp; / &nbsp; Scripted cues</small>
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
  pauseInterview()
  dialog.showModal()
  setup()
})
document.querySelector('#exit').onclick=()=>dialog.close()
dialog.addEventListener('close',stop)

const motion=matchMedia('(prefers-reduced-motion: no-preference)')
const reveal=window.IntersectionObserver && new IntersectionObserver(entries=>{
  for (const entry of entries) if(entry.isIntersecting){
    entry.target.classList.add('in-view')
    reveal.unobserve(entry.target)
  }
})
document.querySelectorAll('article,.context,.desk,.brief h2,.exercise,.split h2,.device,.study li,.study h2').forEach((el,i)=>{
  el.style.setProperty('--delay',(i%3)*65+'ms')
  if (reveal) reveal.observe(el)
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
    ['Pause before the result.', 'We built a study group app.', 'Students could find a study partner by course.'],
    ['Try the sentence without the filler.', '“Matlab, we matched students by course.”', 'We matched students by course.'],
    ['Sit back and look at the camera.', 'Relax your shoulders. Say the closing line at your usual pace.', 'Now every new student can find a study partner.']
  ]
  const alternatives = [
    [
      ['Pause before the example.', 'I enjoy solving everyday problems.', 'Last term I organised a book exchange.'],
      ['Try the sentence without the filler.', '“Matlab, I enjoy working with people.”', 'I enjoy working with people.'],
      ['Take a comfortable stance.', 'Let your shoulders relax.', 'I’d like to bring that experience to this team.']
    ],
    lines,
    [
      ['Pause before your idea.', 'The last campus bus is easy to miss.', 'Our app shows when it will arrive.'],
      ['Try the sentence without the filler.', '“Matlab, the bus timings change every day.”', 'The bus timings change every day.'],
      ['Check your posture.', 'Settle into a comfortable position.', 'We’d like to test it on one campus route.']
    ]
  ]
  const [title,first,last]=alternatives[topic][selected]
  renderScreen(`<small>Practice drill &nbsp; / &nbsp; ${stamp(moments[selected][0])}</small>
    <h2>${title}</h2>
    <p>Read aloud at your own pace. This exercise doesn’t record you.</p>
    <blockquote>${first}</blockquote>
    <button class="gold" data-do="show">${['Pause, then continue','Show the shorter line','Show the closing line'][selected]} →</button>
    <blockquote hidden>${last}</blockquote>
    <button data-do="back">← Back to review</button>`,'drill')
}
