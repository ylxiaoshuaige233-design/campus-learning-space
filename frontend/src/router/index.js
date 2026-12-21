import { createRouter, createWebHistory } from 'vue-router'
import { authStore } from '../stores/auth'

/** 角色对应的首页，登录成功后与越权访问时都用它决定去向 */
export const roleHome = {
  ADMIN: '/admin',
  TEACHER: '/teacher',
  STUDENT: '/student'
}

const routes = [
  { path: '/', redirect: '/login' },
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/LoginView.vue'),
    meta: { public: true }
  },
  {
    path: '/admin',
    name: 'admin-home',
    component: () => import('../views/admin/HomeView.vue'),
    meta: { roles: ['ADMIN'] }
  },
  {
    path: '/teacher',
    name: 'teacher-home',
    component: () => import('../views/teacher/HomeView.vue'),
    meta: { roles: ['TEACHER'] }
  },
  {
    path: '/student',
    name: 'student-home',
    component: () => import('../views/student/HomeView.vue'),
    meta: { roles: ['STUDENT'] }
  },
  {
    path: '/student/seat',
    name: 'student-seat',
    component: () => import('../views/student/SeatReservationView.vue'),
    meta: { roles: ['STUDENT'] }
  },
  {
    path: '/student/reservations',
    name: 'student-reservations',
    component: () => import('../views/student/MyReservationsView.vue'),
    meta: { roles: ['STUDENT'] }
  },
  {
    path: '/teacher/attendance',
    name: 'teacher-attendance',
    component: () => import('../views/teacher/AttendanceView.vue'),
    meta: { roles: ['TEACHER'] }
  },
  {
    path: '/teacher/room-reservation',
    name: 'teacher-room-reservation',
    component: () => import('../views/teacher/RoomReservationView.vue'),
    meta: { roles: ['TEACHER'] }
  },
  {
    path: '/teacher/activities',
    name: 'teacher-activities',
    component: () => import('../views/teacher/ActivityManageView.vue'),
    meta: { roles: ['TEACHER'] }
  },
  {
    path: '/student/activities',
    name: 'student-activities',
    component: () => import('../views/student/ActivityView.vue'),
    meta: { roles: ['STUDENT'] }
  },
  {
    path: '/student/equipments',
    name: 'student-equipments',
    component: () => import('../views/student/EquipmentView.vue'),
    meta: { roles: ['STUDENT'] }
  },
  {
    path: '/teacher/equipments',
    name: 'teacher-equipments',
    component: () => import('../views/teacher/EquipmentView.vue'),
    meta: { roles: ['TEACHER'] }
  },
  {
    path: '/admin/equipments',
    name: 'admin-equipments',
    component: () => import('../views/admin/EquipmentManageView.vue'),
    meta: { roles: ['ADMIN'] }
  },
  {
    path: '/admin/equipment-borrows',
    name: 'admin-equipment-borrows',
    component: () => import('../views/admin/EquipmentBorrowManageView.vue'),
    meta: { roles: ['ADMIN'] }
  },
  {
    path: '/student/credits',
    name: 'student-credits',
    component: () => import('../views/student/CreditView.vue'),
    meta: { roles: ['STUDENT'] }
  },
  {
    path: '/teacher/credits',
    name: 'teacher-credits',
    component: () => import('../views/teacher/CreditView.vue'),
    meta: { roles: ['TEACHER'] }
  },
  {
    path: '/admin/credits',
    name: 'admin-credits',
    component: () => import('../views/admin/CreditManageView.vue'),
    meta: { roles: ['ADMIN'] }
  },
  {
    path: '/student/repairs',
    name: 'student-repairs',
    component: () => import('../views/student/RepairView.vue'),
    meta: { roles: ['STUDENT'] }
  },
  {
    path: '/teacher/repairs',
    name: 'teacher-repairs',
    component: () => import('../views/teacher/RepairView.vue'),
    meta: { roles: ['TEACHER'] }
  },
  {
    path: '/admin/repairs',
    name: 'admin-repairs',
    component: () => import('../views/admin/RepairManageView.vue'),
    meta: { roles: ['ADMIN'] }
  },
  {
    path: '/admin/room-reservations',
    name: 'admin-room-reservations',
    component: () => import('../views/admin/RoomReservationAuditView.vue'),
    meta: { roles: ['ADMIN'] }
  },
  {
    path: '/admin/room-occupancy',
    name: 'admin-room-occupancy',
    component: () => import('../views/admin/RoomOccupancyView.vue'),
    meta: { roles: ['ADMIN'] }
  },
  {
    path: '/student/attendance',
    name: 'student-attendance',
    component: () => import('../views/student/ClassAttendanceView.vue'),
    meta: { roles: ['STUDENT'] }
  },
  {
    // H5 扫码页保持公开访问：未登录时页面自身展示「登录后签到」，登录后回到原地址
    path: '/h5/class-sign/:taskId',
    name: 'class-sign',
    component: () => import('../views/h5/ClassSignView.vue'),
    meta: { public: true }
  },
  {
    path: '/student/notices',
    name: 'student-notices',
    component: () => import('../views/student/NoticeView.vue'),
    meta: { roles: ['STUDENT'] }
  },
  {
    path: '/teacher/notices',
    name: 'teacher-notices',
    component: () => import('../views/teacher/NoticeView.vue'),
    meta: { roles: ['TEACHER'] }
  },
  {
    path: '/admin/announcements',
    name: 'admin-announcements',
    component: () => import('../views/admin/AnnouncementManageView.vue'),
    meta: { roles: ['ADMIN'] }
  },
  {
    path: '/admin/statistics',
    name: 'admin-statistics',
    component: () => import('../views/admin/StatisticsView.vue'),
    meta: { roles: ['ADMIN'] }
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/login'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  // 已登录用户访问登录页，直接回到自己的首页
  if (to.meta.public) {
    if (to.name === 'login' && authStore.token) {
      return roleHome[authStore.roleCode] || true
    }
    return true
  }

  if (!authStore.token) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  const allowed = to.meta.roles
  if (allowed && !allowed.includes(authStore.roleCode)) {
    return roleHome[authStore.roleCode] || { name: 'login' }
  }

  return true
})

export default router
