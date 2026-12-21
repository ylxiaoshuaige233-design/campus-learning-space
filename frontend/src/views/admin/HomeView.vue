<template>
  <AdminLayout>
    <section class="app-page home">
      <header class="page-hero">
        <p class="page-hero__eyebrow">CAMPUS · LEARNING · SPACE</p>
        <h1>管理员端</h1>
        <p class="page-hero__desc">登录成功，当前账号：{{ authStore.user?.realName || authStore.user?.username }}</p>
      </header>

      <div class="module-grid">
        <router-link class="module-card" data-module="repair" to="/admin/repairs">
          <span class="module-card__icon">修</span>
          <span class="module-card__body">
            <strong class="module-card__title">报修管理</strong>
            <small class="module-card__desc">查看设施报修、受理工单、更新维修进度并关闭工单</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </router-link>
        <router-link class="module-card" data-module="credit" to="/admin/credits">
          <span class="module-card__icon">信</span>
          <span class="module-card__body">
            <strong class="module-card__title">信用管理</strong>
            <small class="module-card__desc">查看信用事件、记录处置并审核学生申诉</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </router-link>
        <router-link class="module-card" data-module="equipment" to="/admin/equipments">
          <span class="module-card__icon">台</span>
          <span class="module-card__body">
            <strong class="module-card__title">设备台账</strong>
            <small class="module-card__desc">新增与编辑设备、查看四类库存、调整库存并控制启停</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </router-link>
        <router-link class="module-card" data-module="equipment" to="/admin/equipment-borrows">
          <span class="module-card__icon">办</span>
          <span class="module-card__body">
            <strong class="module-card__title">设备借用办理</strong>
            <small class="module-card__desc">审核借用申请、办理领取登记与归还验收，查看逾期记录</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </router-link>
        <router-link class="module-card" data-module="room" to="/admin/room-reservations">
          <span class="module-card__icon">审</span>
          <span class="module-card__body">
            <strong class="module-card__title">教室预约审核</strong>
            <small class="module-card__desc">查看教师预约申请，审核通过或驳回；通过后自动占用对应教室时段</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </router-link>
        <router-link class="module-card" data-module="room" to="/admin/room-occupancy">
          <span class="module-card__icon">占</span>
          <span class="module-card__body">
            <strong class="module-card__title">教室占用</strong>
            <small class="module-card__desc">按日期查看研讨室与教室的时间槽占用，区分课程课次与教室预约</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </router-link>
        <router-link class="module-card" data-module="stats" to="/admin/statistics">
          <span class="module-card__icon">数</span>
          <span class="module-card__body">
            <strong class="module-card__title">数据统计</strong>
            <small class="module-card__desc">八类业务运行概览、近 7 天趋势与自定义日期范围统计</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </router-link>
        <router-link class="module-card" data-module="notice" to="/admin/announcements">
          <span class="module-card__icon">公</span>
          <span class="module-card__body">
            <strong class="module-card__title">公告管理</strong>
            <small class="module-card__desc">撰写校园公告，控制发布与下架，师生端仅展示已发布内容</small>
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
  </AdminLayout>
</template>

<script setup>
import AdminLayout from '../../layouts/AdminLayout.vue'
import { authStore } from '../../stores/auth'
</script>

<style scoped>
.home {
  display: flex;
  flex-direction: column;
  gap: 20px;
}
</style>
