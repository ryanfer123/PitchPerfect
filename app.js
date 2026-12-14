const wave = document.querySelector('#wave')
for (let i = 0; i < 27; i++) {
  const bar = document.createElement('i')
  bar.style.height = (12 + 80 * Math.abs(Math.sin(i * 4)) * Math.sin(i * Math.PI / 27)) + '%'
  bar.style.animationDelay = -i * 0.17 + 's'
  wave.append(bar)
}

const dialog = document.querySelector('#session')
const preview = document.querySelector('#preview')
const slides = [
  ['Tell me about yourself.', 'Set your phone at eye level and sit comfortably.'],
  ['00:43 · Take a breath', 'Your pace just climbed from 135 to 178 words per minute. Let your next sentence land.'],
  ['01:30 · Review', 'You sped up when you introduced your project at 00:43. Try that transition again with a short pause.']
]
let step = 0
function showStep(index) {
  step = index
  preview.querySelector('h2').textContent = slides[index][0]
  preview.querySelector('p').textContent = slides[index][1]
  preview.querySelector('button').textContent = ['Start example →', 'Review session →', 'Try again ↻'][index]
}
preview.querySelector('button').onclick = () => showStep((step + 1) % slides.length)
document.querySelector('#play').onclick = () => {
  showStep(0)
  dialog.showModal()
}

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
