import { createApp } from 'vue'
import { createPinia } from 'pinia'
import App from './App.vue'
import router from './router'
import './styles/base.css'
import './styles/components.css'
import './styles/review.css'
import './styles/sessions.css'
createApp(App).use(createPinia()).use(router).mount('#app')
