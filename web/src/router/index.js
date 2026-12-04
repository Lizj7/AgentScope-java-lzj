import { createRouter, createWebHistory } from 'vue-router'
const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    { path: '/', redirect: '/runs' },
    { path: '/overview', component: () => import('../views/DashboardView.vue') },
    { path: '/skills', component: () => import('../views/SkillsView.vue') },
    { path: '/skills/library', component: () => import('../views/SkillsView.vue') },
    { path: '/mcps', component: () => import('../views/McpServersView.vue') },
    { path: '/agents', component: () => import('../views/AgentsView.vue') },
    { path: '/runs', component: () => import('../views/ChatView.vue') },
    { path: '/tasks', component: () => import('../views/SessionsView.vue') },
    { path: '/relations', component: () => import('../views/RelationsView.vue') },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
  scrollBehavior: () => ({ top: 0 }),
})
export default router
