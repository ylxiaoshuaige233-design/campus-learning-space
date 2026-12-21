<template>
  <StudentLayout>
    <section class="app-page home">
      <header class="page-hero">
        <p class="page-hero__eyebrow">CAMPUS · LEARNING · SPACE</p>
        <h1>学生端</h1>
        <p class="page-hero__desc">你好，{{ authStore.user?.realName || authStore.user?.username }}</p>
      </header>

      <div class="module-grid">
        <router-link class="module-card" data-module="repair" to="/student/repairs">
          <span class="module-card__icon">修</span>
          <span class="module-card__body">
            <strong class="module-card__title">设施报修</strong>
            <small class="module-card__desc">提交房间、座位或设备故障，查看维修进度与处理结果</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </router-link>
        <router-link class="module-card" data-module="credit" to="/student/credits">
          <span class="module-card__icon">信</span>
          <span class="module-card__body">
            <strong class="module-card__title">我的信用</strong>
            <small class="module-card__desc">查看信用事件、处置记录与申诉结果</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </router-link>
        <router-link class="module-card" data-module="equipment" to="/student/equipments">
          <span class="module-card__icon">借</span>
          <span class="module-card__body">
            <strong class="module-card__title">设备借还</strong>
            <small class="module-card__desc">浏览可借设备、提交借用申请，查看借用状态与应还时间</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </router-link>
        <router-link class="module-card" data-module="activity" to="/student/activities">
          <span class="module-card__icon">活</span>
          <span class="module-card__body">
            <strong class="module-card__title">学习活动</strong>
            <small class="module-card__desc">浏览读书会、讲座与交流活动，报名、签到并提交反馈</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </router-link>
        <router-link class="module-card" data-module="attendance" to="/student/attendance">
          <span class="module-card__icon">签</span>
          <span class="module-card__body">
            <strong class="module-card__title">课堂扫码签到</strong>
            <small class="module-card__desc">查看待签到任务、签到记录并提交请假或补签申请</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </router-link>
        <router-link class="module-card" data-module="seat" to="/student/seat">
          <span class="module-card__icon">座</span>
          <span class="module-card__body">
            <strong class="module-card__title">自习座位预约</strong>
            <small class="module-card__desc">按楼栋、房间、日期和时段可视化选座</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </router-link>
        <router-link class="module-card" data-module="notice" to="/student/notices">
          <span class="module-card__icon">通</span>
          <span class="module-card__body">
            <strong class="module-card__title">通知与公告</strong>
            <small class="module-card__desc">查看校园公告与个人业务通知，标记已读并跟进处理结果</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </router-link>
        <router-link class="module-card" data-module="seat" to="/student/reservations">
          <span class="module-card__icon">约</span>
          <span class="module-card__body">
            <strong class="module-card__title">我的预约</strong>
            <small class="module-card__desc">查看预约记录、状态并取消预约</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </router-link>
      </div>

      <section class="meta-card">
        <h2 class="meta-card__title">账号信息</h2>
        <dl class="meta-list">
          <dt>账号</dt>
          <dd>{{ authStore.user?.username }}</dd>
          <dt>角色</dt>
          <dd>{{ authStore.user?.roleName }}（{{ authStore.user?.roleCode }}）</dd>
          <dt>权限数量</dt>
          <dd>{{ authStore.user?.permissions?.length || 0 }}</dd>
        </dl>
      </section>
    </section>
  </StudentLayout>
</template>

<script setup>
import StudentLayout from '../../layouts/StudentLayout.vue'
import { authStore } from '../../stores/auth'
</script>

<style scoped>
.home {
  display: flex;
  flex-direction: column;
  gap: 20px;
}
</style>
