import axiosClient from './axiosClient';

export interface EventItem {
  eventId: number;
  eventName: string;
  description?: string;
  venue?: string;
  capacity?: number;
  eventType?: string;
  registrationFee?: number;
  upiId?: string;
  registrationStart?: string;
  registrationEnd?: string;
  eventStatus?: string;
  approvalStatus?: string;
  approvalNote?: string;
  approvalCollegeName?: string;
  approvalDepartment?: string;
  eventImage?: string;
  categoryId?: number;
  categoryName?: string;
  organizerId?: number;
  organizerName?: string;
  organizerPhone?: string;
  eventDate?: string;
  startTime?: string;
  endTime?: string;
  registeredSeats?: number;
  availableSeats?: number;
  allowGroupRegistration?: boolean;
  maxGroupSize?: number;
  averageRating?: number;
  totalReviews?: number;
}

export interface EventPage {
  content: EventItem[];
  last: boolean;
  totalElements: number;
  totalPages: number;
}

export interface RegistrationItem {
  registrationId: number;
  eventId?: number;
  eventName?: string;
  registrationDate?: string;
  registrationStatus?: string;
  ticketCode?: string;
  ticketStatus?: string;
  checkedInAt?: string;
  isGroupRegistration?: boolean;
  teamName?: string;
  teamSize?: number;
  teamMembers?: string;
  venue?: string;
  eventDate?: string;
  startTime?: string;
  endTime?: string;
  eventType?: string;
  registrationFee?: number;
  organizerName?: string;
  organizerPhone?: string;
  participantName?: string;
  participantEmail?: string;
  participantMobile?: string;
  participantCollege?: string;
}

export interface PaymentItem {
  paymentId: number;
  registrationId?: number;
  eventName?: string;
  amount?: number;
  paymentStatus?: string;
  refundStatus?: string;
  refundReason?: string;
  refundTransactionId?: string;
  razorpayOrderId?: string;
  razorpayPaymentId?: string;
  paymentDate?: string;
  participantName?: string;
  participantEmail?: string;
}

export interface NotificationItem {
  notificationId: number;
  eventId?: number | null;
  eventName?: string | null;
  notificationType?: string;
  message: string;
  notificationStatus: string;
  createdAt?: string;
}

export interface UpiQrData {
  registrationId: number;
  eventName: string;
  eventImage?: string;
  upiId: string;
  amount: number;
  currency: string;
  upiUri: string;
  qrCodeDataUrl: string;
  paymentStatus: string;
  verificationMessage: string;
}

export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL?.replace(/\/$/, '') || 'http://localhost:8080';

export function resolveCachedImageUrl(rawUrl?: string | null): string {
  if (!rawUrl) return '';
  const trimmed = rawUrl.trim();
  if (trimmed.startsWith('http://') || trimmed.startsWith('https://')) {
    return `${API_BASE_URL}/api/media/image?url=${encodeURIComponent(trimmed)}`;
  }
  return trimmed;
}

export const eventsApi = {
  getAll: () => axiosClient.get<EventItem[]>('/api/events'),
  getRecommended: () => axiosClient.get<EventItem[]>('/api/events/recommended'),
  getPage: (page = 0, size = 9) => axiosClient.get<EventPage>('/api/events/page', { params: { page, size } }),
  search: (keyword: string, page = 0, size = 9) =>
    axiosClient.get<EventPage>('/api/events/search', { params: { keyword, page, size } }),
  getById: (eventId: number) => axiosClient.get<EventItem>(`/api/events/${eventId}`),
  getCategories: () => axiosClient.get<any[]>('/api/event-categories'),
  getColleges: () => axiosClient.get<any[]>('/api/colleges'),
};

export const registrationsApi = {
  register: (payload: {
    eventId: number;
    isGroupRegistration?: boolean;
    teamName?: string;
    teamSize?: number;
    teamMembers?: string;
  }) => axiosClient.post<RegistrationItem>('/api/participant/registrations', payload),
  getMine: () => axiosClient.get<RegistrationItem[]>('/api/participant/registrations/my'),
  cancel: (registrationId: number) =>
    axiosClient.delete<RegistrationItem>(`/api/participant/registrations/${registrationId}`),
  getAvailability: (eventId: number) =>
    axiosClient.get<{ capacity: number; occupiedSeats: number; availableSeats: number }>(
      `/api/participant/registrations/event/${eventId}/availability`
    ),
  getTicketQr: (registrationId: number) =>
    axiosClient.get<{ registrationId: number; ticketCode: string; qrCodeDataUrl: string }>(
      `/api/participant/registrations/${registrationId}/ticket-qr`
    ),
  emailReceipt: (registrationId: number) =>
    axiosClient.post<{ message: string }>(`/api/participant/registrations/${registrationId}/email-receipt`),
};

export const proposalsApi = {
  getMine: () => axiosClient.get<EventItem[]>('/api/participant/event-proposals'),
  submit: (event: any, collegeId: number, department: string) =>
    axiosClient.post<EventItem>('/api/participant/event-proposals', { event, collegeId, department }),
};

export const paymentsApi = {
  initiate: (registrationId: number) =>
    axiosClient.post<any>('/api/participant/payments/initiate', { registrationId }),
  verify: (payload: { razorpayOrderId: string; razorpayPaymentId: string; razorpaySignature: string }) =>
    axiosClient.post<PaymentItem>('/api/participant/payments/verify', payload),
  reconcile: (registrationId: number) =>
    axiosClient.post<PaymentItem>(`/api/participant/payments/registrations/${registrationId}/reconcile`),
  getMine: () => axiosClient.get<PaymentItem[]>('/api/participant/payments/my'),
  getUpiQr: (registrationId: number) =>
    axiosClient.get<UpiQrData>(`/api/participant/payments/registrations/${registrationId}/upi-qr`),
  requestRefund: (paymentId: number, reason: string) =>
    axiosClient.post<PaymentItem>(`/api/participant/payments/${paymentId}/refund-request`, { reason }),
};

export const feedbackApi = {
  submit: (payload: {
    eventId: number;
    rating: number;
    organizationRating?: number;
    speakerRating?: number;
    facilitiesRating?: number;
    comment?: string;
  }) => axiosClient.post<any>('/api/feedback', payload),
  getForEvent: (eventId: number) => axiosClient.get<any[]>(`/api/feedback/event/${eventId}`),
  getAllAdmin: () => axiosClient.get<any[]>('/api/feedback/admin/all'),
};

export const notificationsApi = {
  getAll: () => axiosClient.get<NotificationItem[]>('/api/notifications'),
  getUnreadCount: () => axiosClient.get<number>('/api/notifications/unread-count'),
  markAsRead: (notificationId: number) =>
    axiosClient.put<NotificationItem>(`/api/notifications/${notificationId}/read`),
  markAllAsRead: () => axiosClient.put<{ updated: number }>('/api/notifications/read-all'),
  getPushStatus: () => axiosClient.get<{ configured: boolean }>('/api/notifications/push/status'),
};

export const profileApi = {
  get: () => axiosClient.get<any>('/api/profile'),
  update: (payload: any) => axiosClient.put<any>('/api/profile', payload),
  changePassword: (currentPassword: string, newPassword: string) =>
    axiosClient.post<{ message: string }>('/api/profile/change-password', { currentPassword, newPassword }),
  sendEmailOtp: (email: string) => axiosClient.post<{ message: string }>('/api/users/forgot-password', { email }),
  resetPasswordWithEmailOtp: (email: string, code: string, newPassword: string) =>
    axiosClient.post<{ message: string }>('/api/users/reset-password', { email, code, newPassword }),
  mobileOtpStatus: () => axiosClient.get<{ required: boolean }>('/api/otp/mobile/status'),
  sendMobileOtp: (mobile: string) => axiosClient.post<{ message: string }>('/api/otp/mobile/send', { mobile }),
  verifyMobileOtp: (mobile: string, code: string) =>
    axiosClient.post<{ verified: boolean; mobileVerificationToken: string }>('/api/otp/mobile/verify', { mobile, code }),
  changePasswordWithMobileOtp: (mobileVerificationToken: string, newPassword: string) =>
    axiosClient.post<{ message: string }>('/api/profile/change-password-mobile-otp', { mobileVerificationToken, newPassword }),
  uploadMedia: (file: File) => {
    const form = new FormData();
    form.append('file', file);
    return axiosClient.post<{ secureUrl?: string; url?: string }>('/api/media/upload', form, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
  },
};

export const socialApi = {
  updateUsername: (username: string) => axiosClient.put<any>('/api/social/username', { username }),
  searchProfiles: (q = '') => axiosClient.get<any[]>('/api/social/profiles/search', { params: q ? { q } : {} }),
  getProfile: (userId: number) => axiosClient.get<any>(`/api/social/profiles/${userId}`),
  follow: (userId: number) => axiosClient.post<any>(`/api/social/follows/${userId}`),
  unfollow: (userId: number) => axiosClient.delete<any>(`/api/social/follows/${userId}`),
  getFollowRequests: () => axiosClient.get<any[]>('/api/social/follow-requests'),
  acceptFollowRequest: (followId: number) => axiosClient.post<any>(`/api/social/follow-requests/${followId}/accept`),
  rejectFollowRequest: (followId: number) => axiosClient.post<any>(`/api/social/follow-requests/${followId}/reject`),
  getFollowers: (userId: number) => axiosClient.get<any[]>(`/api/social/profiles/${userId}/followers`),
  getFollowing: (userId: number) => axiosClient.get<any[]>(`/api/social/profiles/${userId}/following`),
  getFeed: (params: { page?: number; size?: number; savedOnly?: boolean; eventId?: number } = {}) =>
    axiosClient.get<{ items: any[]; hasMore?: boolean; totalElements?: number }>('/api/social/feed', { params }),
  createPost: (payload: { content: string; mediaUrl?: string | null; mediaType?: string; eventId?: number | null }) =>
    axiosClient.post<any>('/api/social/posts', payload),
  deletePost: (postId: number) => axiosClient.delete(`/api/social/posts/${postId}`),
  toggleLike: (postId: number) => axiosClient.post<any>(`/api/social/posts/${postId}/like`),
  toggleSave: (postId: number) => axiosClient.post<any>(`/api/social/posts/${postId}/save`),
  getComments: (postId: number) => axiosClient.get<any[]>(`/api/social/posts/${postId}/comments`),
  addComment: (postId: number, content: string) =>
    axiosClient.post<any>(`/api/social/posts/${postId}/comments`, { content }),
  getConversations: () => axiosClient.get<any[]>('/api/social/conversations'),
  startDirect: (targetUserId: number) =>
    axiosClient.post<any>('/api/social/conversations/direct', { targetUserId }),
  createGroup: (title: string, memberIds: number[]) =>
    axiosClient.post<any>('/api/social/conversations/group', { title, memberIds }),
  getMessages: (conversationId: number) =>
    axiosClient.get<any[]>(`/api/social/conversations/${conversationId}/messages`),
  sendMessage: (conversationId: number, content: string) =>
    axiosClient.post<any>(`/api/social/conversations/${conversationId}/messages`, { content }),
};

export const aiApi = {
  ask: (message: string) =>
    axiosClient.post<{
      answer?: string;
      reply?: string;
      recommendedEvents?: EventItem[];
      events?: EventItem[];
    }>('/api/ai/assistant', { message }),
  speak: (text: string) => axiosClient.post<Blob>('/api/ai/voice', { text }, { responseType: 'blob' }),
  searchYouTube: (q: string) => axiosClient.get<any[]>('/api/youtube/search', { params: { q } }),
  parsePoster: (file: File) => {
    const formData = new FormData();
    formData.append('file', file);
    return axiosClient.post<Record<string, any>>('/api/ai/parse-poster', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
  },
};

export const collegeAdminApi = {
  getPending: () => axiosClient.get<EventItem[]>('/api/college-admin/events/pending'),
  getProposals: () => axiosClient.get<EventItem[]>('/api/college-admin/events/proposals'),
  createProposal: (event: any) => axiosClient.post<EventItem>('/api/college-admin/events/proposals', event),
  approve: (eventId: number) => axiosClient.post<EventItem>(`/api/college-admin/events/${eventId}/approve`),
  reject: (eventId: number, reason: string) =>
    axiosClient.post<EventItem>(`/api/college-admin/events/${eventId}/reject`, { reason }),
};

export const adminApi = {
  getAllEvents: () => axiosClient.get<EventItem[]>('/api/admin/events/all'),
  createEvent: (payload: any) => axiosClient.post<EventItem>('/api/admin/events', payload),
  updateEvent: (eventId: number, payload: any) => axiosClient.put<EventItem>(`/api/admin/events/${eventId}`, payload),
  cancelEvent: (eventId: number, reason: string) =>
    axiosClient.put<EventItem>(`/api/admin/events/${eventId}/cancel`, { reason }),
  setEventStatus: (eventId: number, status: string) =>
    axiosClient.put<EventItem>(`/api/admin/events/${eventId}/status`, { status }),
  approveEvent: (eventId: number) => axiosClient.post<EventItem>(`/api/admin/events/${eventId}/approve`),
  rejectEvent: (eventId: number, reason: string) =>
    axiosClient.post<EventItem>(`/api/admin/events/${eventId}/reject`, { reason }),
  getRegistrations: () => axiosClient.get<RegistrationItem[]>('/api/admin/registrations'),
  checkIn: (ticketCode: string) =>
    axiosClient.post<RegistrationItem>('/api/admin/registrations/check-in', { ticketCode }),
  revokeTicket: (registrationId: number) =>
    axiosClient.post<RegistrationItem>(`/api/admin/registrations/${registrationId}/revoke`),
  cancelRegistration: (registrationId: number) =>
    axiosClient.post<RegistrationItem>(`/api/admin/registrations/${registrationId}/cancel`),
  getPayments: () => axiosClient.get<PaymentItem[]>('/api/admin/payments'),
  getRefunds: () => axiosClient.get<PaymentItem[]>('/api/admin/payments/refunds'),
  processRefund: (paymentId: number) => axiosClient.post<PaymentItem>(`/api/admin/payments/${paymentId}/refund/process`),
  completeRefund: (paymentId: number, refundTransactionId: string) =>
    axiosClient.post<PaymentItem>(`/api/admin/payments/${paymentId}/refund/complete`, { refundTransactionId }),
  rejectRefund: (paymentId: number, reason: string) =>
    axiosClient.post<PaymentItem>(`/api/admin/payments/${paymentId}/refund/reject`, { reason }),
  getUsers: () => axiosClient.get<any[]>('/api/users'),
  getAdminApplications: () => axiosClient.get<any[]>('/api/users/admin-applications'),
  approveAdminApp: (userId: number) => axiosClient.post(`/api/users/admin-applications/${userId}/approve`),
  rejectAdminApp: (userId: number) => axiosClient.post(`/api/users/admin-applications/${userId}/reject`),
  blockUser: (userId: number) => axiosClient.post(`/api/users/${userId}/block`),
  activateUser: (userId: number) => axiosClient.post(`/api/users/${userId}/activate`),
  assignUserRole: (userId: number, role: string) => axiosClient.post(`/api/users/${userId}/role`, { role }),
  deleteUser: (userId: number) => axiosClient.delete(`/api/users/${userId}`),
  createCollege: (payload: any) => axiosClient.post('/api/admin/colleges', payload),
  updateCollege: (id: number, payload: any) => axiosClient.put(`/api/admin/colleges/${id}`, payload),
  setCollegeActive: (id: number, active: boolean) => axiosClient.post(`/api/admin/colleges/${id}/active`, { active }),
  deleteCollege: (id: number) => axiosClient.delete(`/api/admin/colleges/${id}`),
  importCollegesCsv: (csv: string) =>
    axiosClient.post<{ imported: number }>('/api/admin/colleges/import', csv, {
      headers: { 'Content-Type': 'text/csv' },
    }),
  createCategory: (payload: { categoryName: string; description?: string }) =>
    axiosClient.post('/api/admin/catalog/categories', payload),
  updateCategory: (id: number, payload: { categoryName: string; description?: string }) =>
    axiosClient.put(`/api/admin/catalog/categories/${id}`, payload),
  setCategoryActive: (id: number, active: boolean) =>
    axiosClient.post(`/api/admin/catalog/categories/${id}/active`, { active }),
  deleteCategory: (id: number) => axiosClient.delete(`/api/admin/catalog/categories/${id}`),
  getOrganizers: () => axiosClient.get<any[]>('/api/admin/catalog/organizers'),
  createOrganizer: (payload: any) => axiosClient.post('/api/admin/catalog/organizers', payload),
  updateOrganizer: (id: number, payload: any) => axiosClient.put(`/api/admin/catalog/organizers/${id}`, payload),
  deleteOrganizer: (id: number) => axiosClient.delete(`/api/admin/catalog/organizers/${id}`),
  getEmailDeliveries: () => axiosClient.get<any[]>('/api/admin/email-deliveries'),
  retryEmail: (id: number) => axiosClient.post(`/api/admin/email-deliveries/${id}/retry`),
  sendTestEmail: (recipient: string) =>
    axiosClient.post<{ message: string }>('/api/admin/email-test', null, { params: { recipient } }),
  getWhatsAppMessages: () => axiosClient.get<any[]>('/api/admin/whatsapp/messages'),
  sendWhatsAppTemplate: (userId: number, title: string, message: string) =>
    axiosClient.post('/api/admin/whatsapp/messages/send', { userId, title, message }),
};

export const competitionApi = {
  get: (eventId: number) => axiosClient.get<{ rounds: any[]; results: any[] }>(`/api/events/${eventId}/competition`),
  addRound: (eventId: number, payload: any) => axiosClient.post(`/api/admin/events/${eventId}/competition/rounds`, payload),
  updateRoundStatus: (eventId: number, roundId: number, status: string) =>
    axiosClient.put(`/api/admin/events/${eventId}/competition/rounds/${roundId}/status`, { status }),
  deleteRound: (eventId: number, roundId: number) =>
    axiosClient.delete(`/api/admin/events/${eventId}/competition/rounds/${roundId}`),
  addResult: (eventId: number, payload: any) => axiosClient.post(`/api/admin/events/${eventId}/competition/results`, payload),
  deleteResult: (eventId: number, resultId: number) =>
    axiosClient.delete(`/api/admin/events/${eventId}/competition/results/${resultId}`),
};

export const collabApi = {
  getWorkspace: (eventId: number) => axiosClient.get<any>(`/api/collab/events/${eventId}`),
  createPost: (
    eventId: number,
    payload: { postKind: string; title?: string; content: string; anonymous?: boolean; teamName?: string; parentId?: number | null; pinned?: boolean }
  ) => axiosClient.post<any>(`/api/collab/events/${eventId}/posts`, payload),
  upvote: (eventId: number, postId: number) => axiosClient.post<any>(`/api/collab/events/${eventId}/posts/${postId}/upvote`),
  answer: (eventId: number, postId: number, answerText?: string) =>
    axiosClient.post<any>(`/api/collab/events/${eventId}/posts/${postId}/answer`, { answer: answerText }),
  broadcast: (eventId: number, title: string, message: string) =>
    axiosClient.post<any>(`/api/collab/events/${eventId}/broadcast`, { title, message }),
  sendTeamReminders: (eventId: number) =>
    axiosClient.post<{ remindedCount: number }>(`/api/collab/events/${eventId}/team-reminders`),
  createPoll: (eventId: number, question: string, options: string[]) =>
    axiosClient.post<any>(`/api/collab/events/${eventId}/polls`, { question, options }),
  votePoll: (eventId: number, pollId: number, optionIndex: number) =>
    axiosClient.post<any>(`/api/collab/events/${eventId}/polls/${pollId}/vote`, { optionIndex }),
  addDocument: (eventId: number, payload: { title: string; description?: string; fileUrl: string; fileType?: string }) =>
    axiosClient.post<any>(`/api/collab/events/${eventId}/documents`, payload),
  deleteDocument: (eventId: number, docId: number) =>
    axiosClient.delete(`/api/collab/events/${eventId}/documents/${docId}`),
  joinCommunityGroup: (eventId: number) =>
    axiosClient.post<{ conversationId: number; title: string; joined: boolean; memberCount: number }>(
      `/api/collab/events/${eventId}/community-group`
    ),
};
