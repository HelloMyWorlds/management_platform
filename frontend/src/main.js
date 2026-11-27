import { createApp } from 'vue'
import App from './App.vue'
import { installFormFeedback } from './formFeedback'
import { ensureTemporal } from './format'
import router from './router'
import './styles/prototype.css'
import './styles/forms.css'

if (!Object.hasOwn(HTMLElement.prototype, 'popover')) {
  import('@oddbird/popover-polyfill')
}

ensureTemporal().finally(() => {
  createApp(App).use(router).mount('#app')
  installFormFeedback()
})
