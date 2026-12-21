<template>
  <TeacherLayout>
    <section class="app-page home">
      <header class="page-hero">
        <p class="page-hero__eyebrow">CAMPUS · LEARNING · SPACE</p>
        <h1>教师端</h1>
        <p class="page-hero__desc">登录成功，当前账号：{{ authStore.user?.realName || authStore.user?.username }}</p>
      </header>

      <div class="module-grid">
        <router-link class="module-card" data-module="repair" to="/teacher/repairs">
          <span class="module-card__icon">修</span>
          <span class="module-card__body">
            <strong class="module-card__title">设施报修</strong>
            <small class="module-card__desc">提交房间、座位或设备故障，查看维修进度与处理结果</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </router-link>
        <router-link class="module-card" data-module="credit" to="/teacher/credits">
          <span class="module-card__icon">信</span>
          <span class="module-card__body">
            <strong class="module-card__title">我的信用</strong>
            <small class="module-card__desc">查看信用事件、处置记录与申诉结果</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </router-link>
        <router-link class="module-card" data-module="equipment" to="/teacher/equipments">
          <span class="module-card__icon">借</span>
          <span class="module-card__body">
            <strong class="module-card__title">设备借还</strong>
            <small class="module-card__desc">浏览可借设备、提交借用申请，查看借用状态与应还时间</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </router-link>
        <router-link class="module-card" data-module="room" to="/teacher/room-reservation">
          <span class="module-card__icon">室</span>
          <span class="module-card__body">
            <strong class="module-card__title">教室预约</strong>
            <small class="module-card__desc">查询开放研讨室与空闲教室、提交预约申请、查看审核状态与取消预约</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </router-link>
        <router-link class="module-card" data-module="activity" to="/teacher/activities">
          <span class="module-card__icon">活</span>
          <span class="module-card__body">
            <strong class="module-card__title">学习活动</strong>
            <small class="module-card__desc">发布读书会、讲座与交流活动，审核报名、创建签到任务并查看反馈</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </router-link>
        <router-link class="module-card" data-module="attendance" to="/teacher/attendance">
          <span class="module-card__icon">签</span>
          <span class="module-card__body">
            <strong class="module-card__title">课堂扫码签到</strong>
            <small class="module-card__desc">创建课次与签到任务、展示动态二维码、查看签到统计与审核申请</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </router-link>
        <router-link class="module-card" data-module="notice" to="/teacher/notices">
          <span class="module-card__icon">通</span>
          <span class="module-card__body">
            <strong class="module-card__title">通知与公告</strong>
            <small class="module-card__desc">查看校园公告与个人业务通知，标记已读并跟进处理结果</small>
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
  </TeacherLayout>
</template>

<script setup>
import TeacherLayout from '../../layouts/TeacherLayout.vue'
import { authStore } from '../../stores/auth'
</script>

<style scoped>
.home {
  display: flex;
  flex-direction: column;
  gap: 20px;
}
</style>
