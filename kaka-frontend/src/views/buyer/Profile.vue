<template>
  <div class="page-container center-page">
    <div class="page-header">
      <div class="page-header-placeholder-title" aria-hidden="true"></div>
      <div class="page-header-placeholder-action" aria-hidden="true"></div>
    </div>

    <el-row :gutter="20">
      <el-col :xs="24" :md="8" :lg="7">
        <div class="panel side-card">
          <div class="side-user" v-loading="loading">
            <el-avatar :size="64" class="side-avatar">{{ initial }}</el-avatar>
            <div class="side-user-info">
              <div class="side-name">{{ displayName }}</div>
              <div class="side-account">{{ profile.account ? `@${profile.account}` : '—' }}</div>
            </div>
          </div>

          <div class="side-tags">
            <el-tag size="small" effect="light">{{ roleText }}</el-tag>
            <el-tag size="small" :type="statusType" effect="light">{{ statusText }}</el-tag>
          </div>

          <div class="side-nav">
            <button
              class="nav-item"
              :class="{ active: activeView === 'profile' }"
              type="button"
              @click="selectView('profile')"
            >
              <el-icon><User /></el-icon><span>{{ $t('个人资料') }}</span>
            </button>
            <button
              v-if="coinPayEnabled"
              class="nav-item"
              :class="{ active: activeView === 'coin' }"
              type="button"
              @click="selectView('coin')"
            >
              <el-icon><Coin /></el-icon><span>{{ $t('卡币钱包') }}</span>
            </button>
            <button
              v-if="isBuyer && shopApplicationAllowed"
              class="nav-item"
              :class="{ active: activeView === 'shopApply' }"
              type="button"
              @click="selectView('shopApply')"
            >
              <el-icon><Shop /></el-icon><span>{{ $t('申请开铺') }}</span>
            </button>
            <button
              class="nav-item"
              :class="{ active: activeView === 'orders' }"
              type="button"
              @click="selectView('orders')"
            >
              <el-icon><List /></el-icon><span>{{ $t('我的订单') }}</span>
            </button>
            <router-link v-if="isAdmin" to="/admin/dashboard" class="nav-item">
              <el-icon><Monitor /></el-icon><span>{{ $t('控制台') }}</span>
            </router-link>
            <button
              v-if="isMerchant"
              class="nav-item"
              :class="{ active: activeView === 'shopApply' }"
              type="button"
              @click="selectView('shopApply')"
            >
              <el-icon><Shop /></el-icon><span>{{ $t('我的店铺') }}</span>
            </button>
            <button class="nav-item" type="button" @click="passwordDialogVisible = true">
              <el-icon><Lock /></el-icon><span>{{ $t('修改密码') }}</span>
            </button>
          </div>
        </div>
      </el-col>

      <el-col :xs="24" :md="16" :lg="17">
        <div class="welcome-card">
          <div class="welcome-content">
            <span class="welcome-label">ACCOUNT OVERVIEW</span>
            <h2>{{ $t('你好，') }}{{ displayName }}</h2>
            <p>{{ roleText }} · {{ statusText }} · {{ $t('注册于') }} {{ profile.createTime || '—' }}</p>
          </div>
          <div class="welcome-decor"><el-icon><User /></el-icon></div>
        </div>

        <template v-if="activeView === 'profile'">
          <div class="panel content-card">
            <div class="card-header">
              <div>
                <h3>{{ $t('基本资料') }}</h3>
                <p>{{ $t('注册信息用于订单通知与账户识别') }}</p>
              </div>
              <div class="profile-status-actions">
                <el-tag :type="profileComplete ? 'success' : 'warning'" size="small" effect="light">
                  {{ profileComplete ? $t('资料已完善') : $t('待完善资料') }}
                </el-tag>
                <el-button link type="primary" @click="openProfileEdit">{{ $t('编辑') }}</el-button>
              </div>
            </div>

            <el-descriptions :column="2" border class="profile-desc">
              <el-descriptions-item :label="$t('登录账号')">{{ profile.account || '—' }}</el-descriptions-item>
              <el-descriptions-item :label="$t('用户昵称')">{{ profile.nickname || '—' }}</el-descriptions-item>
              <el-descriptions-item :label="$t('实名主体')">
                {{ profile.realName || shopApplication?.realName || '—' }}
              </el-descriptions-item>
              <el-descriptions-item :label="$t('身份证号')">
                {{ profile.idCard || shopApplication?.idCard || '—' }}
              </el-descriptions-item>
              <el-descriptions-item :label="$t('手机号')">{{ profile.phone || '—' }}</el-descriptions-item>
              <el-descriptions-item :label="$t('邮箱')">{{ profile.email || '—' }}</el-descriptions-item>
              <el-descriptions-item :label="$t('账号状态')">
                <el-tag :type="statusType" size="small">{{ statusText }}</el-tag>
              </el-descriptions-item>
              <el-descriptions-item :label="$t('注册时间')">{{ profile.createTime || '—' }}</el-descriptions-item>
            </el-descriptions>
          </div>

          <div class="panel content-card security-card">
            <div class="card-header">
              <div>
                <h3>{{ $t('账号安全') }}</h3>
                <p>{{ $t('建议定期更新登录密码') }}</p>
              </div>
            </div>
            <div class="security-row">
              <div class="security-icon"><el-icon><Lock /></el-icon></div>
              <div class="security-text">
                <strong>{{ $t('登录密码') }}</strong>
                <span>{{ $t('通过密码登录当前账号') }}</span>
              </div>
              <el-button @click="passwordDialogVisible = true">{{ $t('修改密码') }}</el-button>
            </div>
          </div>
        </template>

        <template v-else-if="activeView === 'shopApply'">
          <div class="panel content-card" v-loading="shopLoading">
            <div class="card-header">
              <div>
                <h3>{{ isMerchant ? $t('我的店铺') : $t('申请开铺') }}</h3>
                <p>{{ isMerchant ? $t('你申请开通的店铺信息') : $t('提交资料后由管理员审核，通过后账号将自动升级为商户') }}</p>
              </div>
              <div class="shop-header-actions">
                <el-tag size="small" :type="applicationStatusType" effect="light">
                  {{ applicationStatusText }}
                </el-tag>
                <el-button
                  v-if="isMerchant && shopApplication && !qrEditing"
                  link
                  type="primary"
                  @click="startQrEdit"
                >
                  {{ $t('编辑') }}
                </el-button>
              </div>
            </div>

            <el-alert
              v-if="shopApplication?.status === 'PENDING'"
              type="warning"
              :closable="false"
              show-icon
              :title="$t('申请审核中，请耐心等待')"
              :description="$t('管理员审核通过后，账号将自动升级为商户。')"
            />
            <el-alert
              v-else-if="shopApplication?.status === 'REJECTED'"
              type="error"
              :closable="false"
              show-icon
              :title="$t('申请被拒绝：{reason}', { reason: shopApplication.rejectReason || $t('未填写原因') })"
              :description="$t('你可修改资料后重新提交申请。')"
            />

            <el-form
              v-if="shopApplicationAllowed && !isMerchant && (!shopApplication || shopApplication.status === 'REJECTED')"
              ref="shopFormRef"
              :model="shopForm"
              :rules="shopRules"
              label-position="top"
              class="shop-form"
            >
              <el-form-item :label="$t('店铺名称')" prop="shopName">
                <el-input v-model="shopForm.shopName" :placeholder="$t('请输入店铺名称')" autocomplete="off" />
              </el-form-item>
              <el-row :gutter="12">
                <el-col :xs="24" :sm="12">
                  <el-form-item :label="$t('联系人')" prop="contactName">
                    <el-input v-model="shopForm.contactName" :placeholder="$t('请输入联系人')" autocomplete="off" />
                  </el-form-item>
                </el-col>
                <el-col :xs="24" :sm="12">
                  <el-form-item :label="$t('联系电话')" prop="contactPhone">
                    <el-input v-model="shopForm.contactPhone" :placeholder="$t('请输入联系电话')" autocomplete="off" />
                  </el-form-item>
                </el-col>
              </el-row>
              <el-form-item :label="$t('经营范围')" prop="businessScope">
                <el-input v-model="shopForm.businessScope" :placeholder="$t('例如：虚拟商品、充值卡密')" autocomplete="off" />
              </el-form-item>
              <el-row :gutter="12">
                <el-col :xs="24" :sm="12">
                  <el-form-item :label="$t('真实姓名')" prop="realName">
                    <el-input v-model="shopForm.realName" :placeholder="$t('请输入真实姓名')" autocomplete="off" />
                  </el-form-item>
                </el-col>
                <el-col :xs="24" :sm="12">
                  <el-form-item :label="$t('身份证号')" prop="idCard">
                    <el-input v-model="shopForm.idCard" :placeholder="$t('请输入身份证号')" autocomplete="off" maxlength="18" />
                  </el-form-item>
                </el-col>
              </el-row>
              <el-row :gutter="12">
                <el-col :xs="24" :sm="12">
                  <el-form-item :label="$t('微信收款码')">
                    <div class="qr-upload">
                      <el-upload
                        :show-file-list="false"
                        :before-upload="file => uploadQr(file, 'wechatQr')"
                        accept=".jpg,.jpeg,.png,.gif,.webp"
                      >
                        <div v-if="shopForm.wechatQr" class="qr-preview">
                          <img :src="shopForm.wechatQr" :alt="$t('微信收款码')" />
                        </div>
                        <div v-else class="qr-placeholder">
                          <el-icon><Plus /></el-icon>
                          <span>{{ $t('上传微信收款码') }}</span>
                        </div>
                      </el-upload>
                      <el-button v-if="shopForm.wechatQr" link type="danger" @click="shopForm.wechatQr = ''">
                        {{ $t('移除') }}
                      </el-button>
                    </div>
                  </el-form-item>
                </el-col>
                <el-col :xs="24" :sm="12">
                  <el-form-item :label="$t('支付宝收款码')">
                    <div class="qr-upload">
                      <el-upload
                        :show-file-list="false"
                        :before-upload="file => uploadQr(file, 'alipayQr')"
                        accept=".jpg,.jpeg,.png,.gif,.webp"
                      >
                        <div v-if="shopForm.alipayQr" class="qr-preview">
                          <img :src="shopForm.alipayQr" :alt="$t('支付宝收款码')" />
                        </div>
                        <div v-else class="qr-placeholder">
                          <el-icon><Plus /></el-icon>
                          <span>{{ $t('上传支付宝收款码') }}</span>
                        </div>
                      </el-upload>
                      <el-button v-if="shopForm.alipayQr" link type="danger" @click="shopForm.alipayQr = ''">
                        {{ $t('移除') }}
                      </el-button>
                    </div>
                  </el-form-item>
                </el-col>
              </el-row>
              <el-form-item :label="$t('补充说明')">
                <el-input v-model="shopForm.remark" type="textarea" :rows="3" :placeholder="$t('选填')" />
              </el-form-item>
              <el-button type="primary" :loading="shopSubmitting" @click="submitShopApplication">{{ $t('提交申请') }}</el-button>
            </el-form>

            <div v-else-if="qrEditing" class="shop-qr-edit">
              <el-row :gutter="12">
                <el-col :xs="24" :sm="12">
                  <el-form-item :label="$t('微信收款码')">
                    <div class="qr-upload">
                      <el-upload
                        :show-file-list="false"
                        :before-upload="file => uploadQr(file, 'wechatQr', qrEditForm)"
                        accept=".jpg,.jpeg,.png,.gif,.webp"
                      >
                        <div v-if="qrEditForm.wechatQr" class="qr-preview">
                          <img :src="qrEditForm.wechatQr" :alt="$t('微信收款码')" />
                        </div>
                        <div v-else class="qr-placeholder">
                          <el-icon><Plus /></el-icon>
                          <span>{{ $t('上传微信收款码') }}</span>
                        </div>
                      </el-upload>
                      <el-button v-if="qrEditForm.wechatQr" link type="danger" @click="qrEditForm.wechatQr = ''">
                        {{ $t('移除') }}
                      </el-button>
                    </div>
                  </el-form-item>
                </el-col>
                <el-col :xs="24" :sm="12">
                  <el-form-item :label="$t('支付宝收款码')">
                    <div class="qr-upload">
                      <el-upload
                        :show-file-list="false"
                        :before-upload="file => uploadQr(file, 'alipayQr', qrEditForm)"
                        accept=".jpg,.jpeg,.png,.gif,.webp"
                      >
                        <div v-if="qrEditForm.alipayQr" class="qr-preview">
                          <img :src="qrEditForm.alipayQr" :alt="$t('支付宝收款码')" />
                        </div>
                        <div v-else class="qr-placeholder">
                          <el-icon><Plus /></el-icon>
                          <span>{{ $t('上传支付宝收款码') }}</span>
                        </div>
                      </el-upload>
                      <el-button v-if="qrEditForm.alipayQr" link type="danger" @click="qrEditForm.alipayQr = ''">
                        {{ $t('移除') }}
                      </el-button>
                    </div>
                  </el-form-item>
                </el-col>
              </el-row>
              <div class="shop-qr-actions">
                <el-button @click="cancelQrEdit">{{ $t('取消') }}</el-button>
                <el-button type="primary" :loading="qrSaving" @click="saveQrCodes">{{ $t('保存') }}</el-button>
              </div>
            </div>

            <el-descriptions v-else-if="shopApplication" :column="2" border class="profile-desc">
              <el-descriptions-item :label="$t('店铺名称')">{{ shopApplication.shopName }}</el-descriptions-item>
              <el-descriptions-item :label="$t('联系人')">{{ shopApplication.contactName || '—' }}</el-descriptions-item>
              <el-descriptions-item :label="$t('联系电话')">{{ shopApplication.contactPhone || '—' }}</el-descriptions-item>
              <el-descriptions-item :label="$t('经营范围')">{{ shopApplication.businessScope || '—' }}</el-descriptions-item>
              <el-descriptions-item :label="$t('补充说明')" :span="2">{{ shopApplication.remark || '—' }}</el-descriptions-item>
              <el-descriptions-item :label="$t('微信收款码')">
                <el-image
                  v-if="shopApplication.wechatQr"
                  :src="shopApplication.wechatQr"
                  style="width: 88px; height: 88px"
                  fit="contain"
                  :preview-src-list="[shopApplication.wechatQr]"
                />
                <span v-else>—</span>
              </el-descriptions-item>
              <el-descriptions-item :label="$t('支付宝收款码')">
                <el-image
                  v-if="shopApplication.alipayQr"
                  :src="shopApplication.alipayQr"
                  style="width: 88px; height: 88px"
                  fit="contain"
                  :preview-src-list="[shopApplication.alipayQr]"
                />
                <span v-else>—</span>
              </el-descriptions-item>
              <el-descriptions-item :label="$t('申请时间')">{{ shopApplication.createTime || '—' }}</el-descriptions-item>
              <el-descriptions-item :label="$t('审核时间')">{{ shopApplication.auditTime || '—' }}</el-descriptions-item>
            </el-descriptions>
            <el-empty v-else :description="$t('暂无店铺申请信息')" :image-size="80" />
          </div>
        </template>

        <template v-else-if="activeView === 'coin'">
          <div v-loading="coinLoading" class="panel content-card">
            <div class="card-header">
              <div>
                <h3>{{ $t('卡币钱包') }}</h3>
                <p>{{ $t('卡币钱包账户信息，1 卡币对标 1 积分，可用于平台商品支付') }}</p>
              </div>
              <el-tag type="warning" effect="light">{{ $t('卡币余额') }} {{ formatCoin(coinAccount.coinAmount) }}</el-tag>
            </div>

            <el-descriptions :column="3" border class="coin-summary">
              <el-descriptions-item :label="$t('当前卡币')">{{ formatCoin(coinAccount.coinAmount) }}</el-descriptions-item>
              <el-descriptions-item :label="$t('累计获得')">{{ formatCoin(coinAccount.coinInTotal) }}</el-descriptions-item>
              <el-descriptions-item :label="$t('累计消费')">{{ formatCoin(coinAccount.coinOutTotal) }}</el-descriptions-item>
            </el-descriptions>

            <div class="wallet-section-title">
              <h4>{{ $t('快捷入口') }}</h4>
              <p>{{ $t('兑换购买到的兑换码，或前往外部渠道购买卡币') }}</p>
            </div>
            <div class="coin-actions">
              <el-button type="primary" class="redeem-entry" @click="openRedeemDialog">
                <el-icon><Ticket /></el-icon>{{ $t('卡币兑换') }}
              </el-button>
              <el-link
                v-if="coinPurchaseUrl"
                :href="coinPurchaseUrl"
                target="_blank"
                type="primary"
                class="coin-buy-link"
              >
                {{ $t('前往链动小铺购买卡币') }}<el-icon><ArrowRight /></el-icon>
              </el-link>
              <span v-else class="coin-buy-link coin-buy-muted">{{ $t('管理员尚未配置卡币购买链接') }}</span>
            </div>

            <div class="coin-flow-title">{{ $t('卡币明细') }}</div>
            <el-table :data="coinFlows" border size="small" :empty-text="$t('暂无卡币流水')">
              <el-table-column :label="$t('类型')" width="120">
                <template #default="{ row }">{{ coinFlowText(row.type) }}</template>
              </el-table-column>
              <el-table-column :label="$t('变动')" width="120">
                <template #default="{ row }">
                  <span :class="Number(row.amount) >= 0 ? 'coin-in' : 'coin-out'">
                    {{ Number(row.amount) > 0 ? '+' : '' }}{{ formatCoin(row.amount) }}
                  </span>
                </template>
              </el-table-column>
              <el-table-column prop="remark" :label="$t('说明')" min-width="180" />
              <el-table-column :label="$t('时间')" width="170">
                <template #default="{ row }">{{ row.createTime || '—' }}</template>
              </el-table-column>
            </el-table>
            <div v-if="showCoinPagination" class="order-pagination">
              <el-pagination
                background
                layout="prev, pager, next"
                :total="coinFlowTotal"
                :page-size="coinSize"
                v-model:current-page="coinPage"
                @current-change="loadCoinAccount"
              />
            </div>
          </div>
        </template>

        <div v-else class="panel content-card orders-card">
          <div class="card-header">
            <div>
              <h3>{{ $t('我的订单') }}</h3>
              <p>{{ $t('按最近下单时间排列，每页 5 条') }}</p>
            </div>
            <el-tag size="small" effect="light">{{ $t('共') }} {{ orderTotal }} {{ $t('条') }}</el-tag>
          </div>

          <div v-loading="orderLoading" class="order-list">
            <el-empty
              v-if="!orderLoading && !orderList.length"
              class="order-empty"
              :description="$t('暂无订单记录')"
              :image-size="80"
            />

            <router-link
              v-for="order in orderList"
              :key="order.id"
              :to="`/order/${order.id}`"
              class="order-card"
            >
              <div class="order-goods-img">
                <span class="order-goods-emoji">🎫</span>
                <el-tag
                  :type="orderStatusType(order.status)"
                  size="small"
                  effect="light"
                  class="order-status-tag"
                >
                  {{ orderStatusText(order.status) }}
                </el-tag>
              </div>
              <div class="order-goods-body">
                <h3 class="order-product" :title="order.productName">{{ order.productName }}</h3>
                <p class="order-no" :title="order.orderNo">{{ $t('订单号') }} {{ order.orderNo }}</p>
                <div class="order-meta">
                  <span>{{ $t('下单日期：') }}{{ formatDate(order.createTime) }}</span>
                  <span>{{ $t('数量：') }}{{ order.quantity }}</span>
                  <span>{{ $t('支付方式：') }}{{ channelText(order.payChannel) }}</span>
                  <span>{{ $t('支付状态：') }}{{ orderStatusText(order.status) }}</span>
                </div>
                <div class="order-card-foot">
                  <div class="order-amount"><small>¥</small>{{ formatPrice(order.payAmount) }}</div>
                  <span class="order-detail-link">
                    {{ $t('查看详情') }}<el-icon><ArrowRight /></el-icon>
                  </span>
                </div>
              </div>
            </router-link>
          </div>

          <div v-if="showOrderPagination" class="order-pagination">
            <el-pagination
              background
              layout="prev, pager, next"
              :total="orderTotal"
              :page-size="orderSize"
              v-model:current-page="orderPage"
              @current-change="loadOrders"
            />
          </div>
        </div>
      </el-col>
    </el-row>

    <el-dialog v-model="redeemDialogVisible" :title="$t('卡币兑换')" width="460px" destroy-on-close>
      <p class="redeem-dialog-tip">{{ $t('输入已购买的兑换码，兑换成功后卡币将立即充值到当前账户。') }}</p>
      <el-input v-model="redeemCode" :placeholder="$t('请输入兑换码')" clearable @keyup.enter="redeemCoin" />
      <template #footer>
        <el-button @click="redeemDialogVisible = false">{{ $t('取消') }}</el-button>
        <el-button type="primary" :loading="redeeming" @click="redeemCoin">{{ $t('确认兑换') }}</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="profileEditVisible" :title="$t('编辑个人资料')" width="480px">
      <el-form
        ref="profileEditFormRef"
        :model="profileEditForm"
        :rules="profileEditRules"
        label-position="top"
      >
        <el-form-item :label="$t('用户昵称')" prop="nickname">
          <el-input v-model="profileEditForm.nickname" :placeholder="$t('请输入昵称')" maxlength="64" />
        </el-form-item>
        <el-form-item :label="$t('手机号')" prop="phone">
          <el-input v-model="profileEditForm.phone" :placeholder="$t('请输入手机号')" maxlength="32" />
        </el-form-item>
        <el-form-item v-if="realNameEditable" :label="$t('真实姓名')" prop="realName">
          <el-input v-model="profileEditForm.realName" :placeholder="$t('请输入真实姓名')" />
        </el-form-item>
        <el-form-item v-if="idCardEditable" :label="$t('身份证号')" prop="idCard">
          <el-input v-model="profileEditForm.idCard" :placeholder="$t('请输入身份证号')" maxlength="18" />
        </el-form-item>
        <el-alert
          v-if="!realNameEditable || !idCardEditable"
          type="info"
          :closable="false"
          show-icon
          :title="$t('已完善的实名信息不可自行修改，如需变更请联系管理员')"
          class="profile-edit-tip"
        />
      </el-form>
      <template #footer>
        <el-button @click="profileEditVisible = false">{{ $t('取消') }}</el-button>
        <el-button type="primary" :loading="profileEditSaving" @click="saveProfile">{{ $t('保存') }}</el-button>
      </template>
    </el-dialog>

    <ChangePasswordDialog v-model="passwordDialogVisible" @success="onPasswordChanged" />
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
import { useAuthStore } from '@/store/auth'
import { readSystemConfig, syncPublicSystemConfig } from '@/utils/systemConfig'
import ChangePasswordDialog from '@/components/ChangePasswordDialog.vue'
import { tr } from '@/i18n'

const router = useRouter()
const auth = useAuthStore()
const loading = ref(false)
const passwordDialogVisible = ref(false)
const profile = ref({})
const systemConfig = ref(readSystemConfig())
const shopApplicationAllowed = computed(() => systemConfig.value.allowShopApplication !== false)
const coinPayEnabled = computed(() => systemConfig.value.coinPayEnabled === true)
const coinPurchaseUrl = computed(() => systemConfig.value.coinPurchaseUrl || '')
const coinAccount = ref({})
const coinLoading = ref(false)
const coinPage = ref(1)
const coinSize = 5
const coinFlowTotal = computed(() => Number(coinAccount.value.flowPage?.total || 0))
const showCoinPagination = computed(() => coinFlowTotal.value > coinSize)
const redeemDialogVisible = ref(false)
const redeemCode = ref('')
const redeeming = ref(false)
const coinFlows = computed(() => coinAccount.value.flows || [])
const profileEditVisible = ref(false)
const profileEditSaving = ref(false)
const profileEditFormRef = ref()
const profileEditForm = reactive({
  nickname: '',
  phone: '',
  realName: '',
  idCard: ''
})
const profileEditRules = {
  nickname: [{ required: true, message: tr('请输入用户昵称'), trigger: 'blur' }],
  phone: [{ required: true, message: tr('请输入手机号'), trigger: 'blur' }]
}

const activeView = ref('profile')
const orderList = ref([])
const orderTotal = ref(0)
const orderPage = ref(1)
const orderSize = 5
const orderLoading = ref(false)
const showOrderPagination = computed(() => orderTotal.value > orderSize)

const shopFormRef = ref()
const shopSubmitting = ref(false)
const shopLoading = ref(false)
const shopApplication = ref(null)
const shopForm = reactive({
  shopName: '',
  contactName: '',
  contactPhone: '',
  businessScope: '',
  realName: '',
  idCard: '',
  remark: '',
  wechatQr: '',
  alipayQr: ''
})
const qrEditing = ref(false)
const qrSaving = ref(false)
const qrEditForm = reactive({ wechatQr: '', alipayQr: '' })
const shopRules = {
  shopName: [{ required: true, message: tr('请输入店铺名称'), trigger: 'blur' }],
  contactName: [{ required: true, message: tr('请输入联系人'), trigger: 'blur' }],
  contactPhone: [{ required: true, message: tr('请输入联系电话'), trigger: 'blur' }],
  businessScope: [{ required: true, message: tr('请输入经营范围'), trigger: 'blur' }],
  realName: [{ required: true, message: tr('请输入真实姓名'), trigger: 'blur' }],
  idCard: [{ required: true, message: tr('请输入身份证号'), trigger: 'blur' }]
}

const displayName = computed(() => profile.value.nickname || profile.value.account || tr('用户'))
const initial = computed(() => displayName.value.charAt(0).toUpperCase())
const roleText = computed(() => ({
  ADMIN: tr('管理员'),
  MERCHANT: tr('商户'),
  BUYER: tr('会员')
}[profile.value.role] || tr('用户')))
const statusText = computed(() => profile.value.status === 'ENABLE' ? tr('启用') : tr('禁用'))
const statusType = computed(() => profile.value.status === 'ENABLE' ? 'success' : 'info')
const isAdmin = computed(() => profile.value.role === 'ADMIN')
const isMerchant = computed(() => profile.value.role === 'MERCHANT')
const isBuyer = computed(() => profile.value.role === 'BUYER')
const applicationStatusText = computed(() => ({
  PENDING: tr('审核中'),
  APPROVED: tr('已通过'),
  REJECTED: tr('已拒绝')
}[shopApplication.value?.status] || tr('未申请')))
const applicationStatusType = computed(() => ({
  PENDING: 'warning',
  APPROVED: 'success',
  REJECTED: 'danger'
}[shopApplication.value?.status] || 'info'))
const profileComplete = computed(() => Boolean(
  profile.value.nickname && profile.value.phone && profile.value.email
))
const realNameEditable = computed(() =>
  !profile.value.realName && !shopApplication.value?.realName
)
const idCardEditable = computed(() =>
  !profile.value.idCard && !shopApplication.value?.idCard
)

const orderStatusMap = {
  PENDING_PAY: tr('待支付'),
  WAIT_SELLER_CONFIRM: tr('待卖家支付确认'),
  TO_SHIP: tr('待发货'),
  SHIPPED: tr('已发货'),
  COMPLETED: tr('已完成'),
  REFUNDING: tr('退款中'),
  REFUNDED: tr('已退款'),
  CLOSED: tr('已关闭'),
  ABNORMAL: tr('异常')
}
const orderStatusTypeMap = {
  COMPLETED: 'success',
  PENDING_PAY: 'warning',
  WAIT_SELLER_CONFIRM: 'warning',
  TO_SHIP: 'warning',
  SHIPPED: 'primary',
  REFUNDING: 'danger',
  REFUNDED: 'info',
  CLOSED: 'info',
  ABNORMAL: 'danger'
}
const channelMap = {
  ALIPAY: tr('支付宝'),
  WECHAT: tr('微信支付'),
  PAYPAL: 'PayPal',
  OFFLINE_ALIPAY: tr('支付宝（线下）'),
  OFFLINE_WECHAT: tr('微信支付（线下）'),
  ONLINE_ALIPAY: tr('支付宝（在线）'),
  ONLINE_WECHAT: tr('微信支付（在线）'),
  ONLINE_PAYPAL: tr('PayPal（在线）'),
  COIN: tr('卡币支付'),
  USDT_TEST: 'USDT'
}

function orderStatusText(status) {
  return orderStatusMap[status] || status || '—'
}

function orderStatusType(status) {
  return orderStatusTypeMap[status] || 'info'
}

function channelText(channel) {
  return channelMap[channel] || channel || '—'
}

function formatDate(value) {
  return String(value || '').slice(0, 10) || '—'
}

function formatPrice(value) {
  const amount = Number(value)
  return Number.isFinite(amount) ? amount.toFixed(2) : '—'
}

function formatCoin(value) {
  return formatPrice(value)
}

function coinFlowText(type) {
  return ({
    COIN_REDEEM: tr('兑换获得'),
    COIN_PAY: tr('订单支付'),
    COIN_REFUND: tr('订单退款')
  })[type] || type || '—'
}

async function loadCoinAccount() {
  coinLoading.value = true
  try {
    const res = await request.get('/coin/account', {
      params: { page: coinPage.value, size: coinSize }
    })
    coinAccount.value = res.data || {}
  } finally {
    coinLoading.value = false
  }
}

function openRedeemDialog() {
  redeemCode.value = ''
  redeemDialogVisible.value = true
}

async function redeemCoin() {
  if (!redeemCode.value || !redeemCode.value.trim()) {
    ElMessage.warning(tr('请输入兑换码'))
    return
  }
  redeeming.value = true
  try {
    await request.post('/coin/redeem', { code: redeemCode.value.trim() })
    ElMessage.success(tr('卡币兑换成功，余额已充值'))
    redeemCode.value = ''
    redeemDialogVisible.value = false
    coinPage.value = 1
    await loadCoinAccount()
  } catch {
    // 错误由请求拦截器统一提示
  } finally {
    redeeming.value = false
  }
}

async function load() {
  loading.value = true
  try {
    const res = await request.get('/auth/me')
    profile.value = res.data || {}
    auth.setUser(profile.value)
    if (activeView.value === 'shopApply' && !isBuyer.value && !isMerchant.value) {
      activeView.value = 'profile'
    }
    if (isBuyer.value || isMerchant.value) {
      await loadShopApplication()
    }
  } finally {
    loading.value = false
  }
}

async function loadOrders() {
  orderLoading.value = true
  try {
    const res = await request.get('/orders/my', {
      params: { page: orderPage.value, size: orderSize }
    })
    orderTotal.value = res.data?.total || 0
    orderList.value = (res.data?.list || []).slice().sort((a, b) =>
      String(b.createTime || '').localeCompare(String(a.createTime || ''))
    )
  } finally {
    orderLoading.value = false
  }
}

async function loadShopApplication() {
  shopLoading.value = true
  try {
    const res = await request.get('/shops/application/me')
    shopApplication.value = res.data || null
  } finally {
    shopLoading.value = false
  }
}

async function uploadQr(file, field, target = shopForm) {
  const formData = new FormData()
  formData.append('file', file)
  try {
    const res = await request.post('/files/upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    target[field] = res.data?.url || ''
    ElMessage.success(tr('收款码已上传'))
  } finally {
    // before-upload 固定返回 false，由这里接管上传
  }
  return false
}

async function submitShopApplication() {
  try {
    await shopFormRef.value.validate()
  } catch {
    return
  }
  shopSubmitting.value = true
  try {
    await request.post('/shops/application', { ...shopForm })
    ElMessage.success(tr('开铺申请已提交，请等待管理员审核'))
    shopApplication.value = { status: 'PENDING' }
    await loadShopApplication()
  } finally {
    shopSubmitting.value = false
  }
}

function startQrEdit() {
  qrEditForm.wechatQr = shopApplication.value?.wechatQr || ''
  qrEditForm.alipayQr = shopApplication.value?.alipayQr || ''
  qrEditing.value = true
}

function cancelQrEdit() {
  qrEditing.value = false
}

async function saveQrCodes() {
  qrSaving.value = true
  try {
    await request.put('/shops/application/qr', { ...qrEditForm })
    ElMessage.success(tr('收款码已更新'))
    qrEditing.value = false
    await loadShopApplication()
  } finally {
    qrSaving.value = false
  }
}

function selectView(view) {
  activeView.value = view
  if (view !== 'shopApply') {
    qrEditing.value = false
  }
  if (view === 'orders') {
    loadOrders()
  } else if (view === 'shopApply') {
    load()
  } else if (view === 'coin') {
    loadCoinAccount()
  }
}

function openProfileEdit() {
  profileEditForm.nickname = profile.value.nickname || ''
  profileEditForm.phone = profile.value.phone || ''
  profileEditForm.realName = ''
  profileEditForm.idCard = ''
  profileEditVisible.value = true
}

async function saveProfile() {
  try {
    await profileEditFormRef.value.validate()
  } catch {
    return
  }
  profileEditSaving.value = true
  try {
    const payload = {
      nickname: profileEditForm.nickname.trim(),
      phone: profileEditForm.phone.trim()
    }
    const realName = profileEditForm.realName.trim()
    const idCard = profileEditForm.idCard.trim()
    if (realNameEditable.value && realName) {
      payload.realName = realName
    }
    if (idCardEditable.value && idCard) {
      payload.idCard = idCard
    }
    await request.put('/auth/profile', payload)
    ElMessage.success(tr('个人资料已更新'))
    profileEditVisible.value = false
    await load()
  } finally {
    profileEditSaving.value = false
  }
}

function onPasswordChanged() {
  auth.logout()
  router.push('/login')
}

onMounted(async () => {
  systemConfig.value = await syncPublicSystemConfig()
  if (!coinPayEnabled.value && activeView.value === 'coin') {
    activeView.value = 'profile'
  }
  load()
})
</script>

<style scoped>
.center-page {
  max-width: 1240px;
  margin: 0 auto;
}

.page-header-placeholder-title {
  height: 52px;
}

.page-header-placeholder-action {
  height: 32px;
}

.side-card {
  padding: 20px;
}

.side-user {
  display: flex;
  align-items: center;
  gap: 14px;
  min-height: 72px;
}

.side-avatar {
  background: linear-gradient(135deg, #6366f1, #06b6d4);
  color: #fff;
  font-size: 24px;
  font-weight: 700;
}

.side-user-info {
  min-width: 0;
}

.side-name {
  overflow: hidden;
  font-size: 17px;
  font-weight: 700;
  color: var(--color-text);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.side-account {
  margin-top: 2px;
  font-size: 12px;
  color: var(--color-text-muted);
}

.side-tags {
  display: flex;
  gap: 8px;
  margin: 18px 0 20px;
}

.side-nav {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding-top: 12px;
  border-top: 1px solid var(--color-border);
}

.nav-item {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 10px 12px;
  border: none;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-secondary);
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  text-align: left;
  cursor: pointer;
  transition: all 0.2s ease;
}

.nav-item:hover {
  background: #f8f9ff;
  color: var(--brand-primary);
}

.nav-item.active {
  background: var(--brand-gradient-soft);
  color: var(--brand-primary);
  font-weight: 600;
}

.welcome-card {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: 168px;
  padding: 28px 32px;
  border-radius: var(--radius-lg);
  background: var(--brand-gradient);
  color: #fff;
  overflow: hidden;
}

.welcome-label {
  font-size: 11px;
  letter-spacing: 0.16em;
  opacity: 0.72;
}

.welcome-content h2 {
  margin: 10px 0 6px;
  font-size: 26px;
  font-weight: 700;
}

.welcome-content p {
  margin: 0;
  font-size: 13px;
  opacity: 0.85;
}

.welcome-decor {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 96px;
  height: 96px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.14);
  font-size: 44px;
}

.content-card {
  margin-top: 16px;
  padding: 20px;
}

.card-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 18px;
}

.card-header h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--color-text);
}

.card-header p {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--color-text-muted);
}

.profile-status-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.profile-desc {
  max-width: 100%;
}

.profile-edit-tip {
  margin-top: 4px;
}

.security-card {
  padding-bottom: 8px;
}

.security-row {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px 0;
  border-top: 1px solid var(--color-border);
}

.coin-summary {
  margin-bottom: 20px;
}

.coin-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-bg);
}

.wallet-section-title {
  margin: 22px 0 10px;
}

.wallet-section-title h4 {
  margin: 0;
  font-size: 14px;
  font-weight: 700;
  color: var(--color-text);
}

.wallet-section-title p {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--color-text-muted);
}

.redeem-entry {
  min-width: 140px;
}

.redeem-dialog-tip {
  margin: 0 0 12px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--color-text-muted);
}

.coin-buy-link {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.coin-buy-muted {
  font-size: 12px;
  color: var(--color-text-muted);
}

.coin-flow-title {
  margin: 22px 0 10px;
  font-size: 14px;
  font-weight: 700;
  color: var(--color-text);
}

.coin-in {
  color: #16a34a;
}

.coin-out {
  color: #ef4444;
}

.security-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 40px;
  height: 40px;
  border-radius: 10px;
  background: #eef2ff;
  color: var(--brand-primary);
  font-size: 18px;
}

.security-text {
  display: flex;
  flex: 1;
  flex-direction: column;
}

.security-text strong {
  font-size: 14px;
}

.security-text span {
  margin-top: 2px;
  font-size: 12px;
  color: var(--color-text-muted);
}

.order-list {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  align-content: start;
  gap: 20px;
  min-height: 180px;
}

.order-empty {
  grid-column: 1 / -1;
}

.order-card {
  display: flex;
  flex-direction: column;
  overflow: hidden;
  color: inherit;
  text-decoration: none;
  background: #fff;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  box-shadow: var(--shadow-sm);
  transition: transform 0.25s ease, box-shadow 0.25s ease, border-color 0.25s ease;
}

.order-card:hover {
  transform: translateY(-4px);
  border-color: #c7d2fe;
  box-shadow: var(--shadow-lg);
}

.order-goods-img {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  height: 112px;
  background: var(--brand-gradient-soft);
}

.order-goods-emoji {
  font-size: 40px;
  filter: drop-shadow(0 6px 8px rgba(79, 70, 229, 0.18));
}

.order-status-tag {
  position: absolute;
  top: 10px;
  left: 10px;
}

.order-goods-body {
  display: flex;
  flex-direction: column;
  flex: 1;
  padding: 16px;
}

.order-product {
  margin: 0 0 4px;
  overflow: hidden;
  font-size: 15px;
  font-weight: 600;
  line-height: 1.5;
  color: var(--color-text);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.order-no {
  margin: 0;
  overflow: hidden;
  font-size: 11px;
  color: var(--color-text-muted);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.order-meta {
  display: flex;
  flex-direction: column;
  gap: 4px;
  margin-top: 10px;
  font-size: 12px;
  color: var(--color-text-muted);
}

.order-card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: auto;
  padding-top: 14px;
}

.order-amount {
  color: #ef4444;
  font-size: 21px;
  font-weight: 700;
  letter-spacing: -0.02em;
}

.order-amount small {
  margin-right: 2px;
  font-size: 13px;
}

.order-detail-link {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--brand-primary);
  font-size: 12px;
  font-weight: 600;
}

.order-pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.shop-form {
  margin-top: 18px;
  max-width: 720px;
}

.shop-header-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.shop-qr-edit {
  margin-top: 18px;
  max-width: 720px;
}

.shop-qr-actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 16px;
}

.qr-upload {
  display: flex;
  align-items: flex-start;
  gap: 8px;
}

.qr-preview,
.qr-placeholder {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 96px;
  height: 96px;
  border: 1px dashed var(--color-border);
  border-radius: var(--radius-sm);
  background: #f8fafc;
  color: var(--color-text-muted);
  overflow: hidden;
  cursor: pointer;
}

.qr-preview img {
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.qr-placeholder {
  flex-direction: column;
  gap: 4px;
  font-size: 12px;
  text-align: center;
}

@media (max-width: 768px) {
  .welcome-card {
    padding: 22px;
  }

  .welcome-decor {
    display: none;
  }

  .card-header {
    flex-direction: column;
  }

  .order-card-foot {
    align-items: flex-end;
  }
}
</style>
