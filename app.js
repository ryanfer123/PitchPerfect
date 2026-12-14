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
