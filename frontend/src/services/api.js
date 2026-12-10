import axios from 'axios';
import { Capacitor } from '@capacitor/core';

/**
 * Resolves the API Base URL from Vite's centralized environment variable:
 * - Local PC: VITE_API_URL=http://localhost:8080/api (from .env or .env.development)
 * - Mobile / Forwarded: VITE_API_URL=https://<your-forwarded-backend-url>/api (from .env.forward)
 */
export const getApiBaseUrl = () => {
  if (typeof window !== 'undefined') {
    // 0. If running inside a native Capacitor app (Android / iOS):
    // Always connect to the live backend on Render
    if (Capacitor.isNativePlatform()) {
      return 'https://collegeservices-backend.onrender.com/api';
    }

    const host = window.location.hostname;
    const isLocal =
      host === 'localhost' ||
      host === '127.0.0.1' ||
      host === '::1';

    // 1. If running on PC browser (localhost / 127.0.0.1):
    if (isLocal) {
      return 'http://localhost:8080/api';
    }

    // 2. If running on Mobile / Remote / Tunnel (non-localhost):
    // NEVER call localhost from a mobile browser!
    const envUrl = import.meta.env.VITE_API_URL;

    // Check if VITE_API_URL is explicitly set to an external URL (NOT localhost and not a placeholder)
    if (
      envUrl &&
      typeof envUrl === 'string' &&
      envUrl.trim() !== '' &&
      !envUrl.includes('localhost') &&
      !envUrl.includes('127.0.0.1') &&
      !envUrl.includes('YOUR_FORWARDED_BACKEND_URL') &&
      !envUrl.includes('<')
    ) {
      const clean = envUrl.trim().replace(/\/+$/, '');
      return clean.endsWith('/api') ? clean : `${clean}/api`;
    }

    // Automatically resolve VS Code Dev Tunnels backend (port 5173 -> port 8080)
    if (host.includes('-5173.') && host.includes('devtunnels.ms')) {
      const backendHost = host.replace('-5173.', '-8080.');
      return `${window.location.protocol}//${backendHost}/api`;
    }

    // Automatically resolve GitHub Codespaces tunnel backend (port 5173 -> port 8080)
    if (host.includes('-5173.') && (host.includes('.app.github.dev') || host.includes('.preview.app.github.dev'))) {
      const backendHost = host.replace('-5173.', '-8080.');
      return `${window.location.protocol}//${backendHost}/api`;
    }

    // Fallback for deployed production environments (e.g. Vercel / remote hosting):
    // Connect to the deployed Render backend
    return 'https://collegeservices-backend.onrender.com/api';
  }

  return 'http://localhost:8080/api';
};

const api = axios.create({
  baseURL: getApiBaseUrl(),
  headers: {
    'Content-Type': 'application/json',
  },
});

// Request interceptor: automatically ensures base URL and attaches JWT token
api.interceptors.request.use(
  (config) => {
    config.baseURL = getApiBaseUrl();
    const token = localStorage.getItem('token');
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

// Response interceptor: auto logout on 401 and descriptive error handling
api.interceptors.response.use(
  (response) => response.data,
  (error) => {
    if (error.response && error.response.status === 401) {
      localStorage.removeItem('token');
      localStorage.removeItem('user');
      if (window.location.pathname !== '/login') {
        window.location.href = '/login';
      }
    }
    let message =
      error.response?.data?.message ||
      error.response?.data?.error ||
      error.message ||
      'An unexpected error occurred';
    if (error.message === 'Network Error' && !error.response) {
      message = `Cannot reach backend API at ${getApiBaseUrl()}. Please verify Spring Boot (port 8080) is running and accessible.`;
    }
    return Promise.reject(new Error(message));
  }
);

export const authApi = {
  login: (credentials) => api.post('/auth/login', credentials),
  getMe: () => api.get('/auth/me'),
  changePassword: (data) => api.post('/auth/change-password', data),
  forgotPassword: (data) => api.post('/auth/forgot-password', data),
  resetPassword: (data) => api.post('/auth/reset-password', data),
};

export const seminarApi = {
  getHalls: (assignedOnly = false) => api.get('/seminar/halls', { params: assignedOnly ? { assignedOnly: true } : {} }),
  getMyAssignedHalls: () => api.get('/seminar/halls/my'),
  getAvailability: (hallId, date) => api.get(`/seminar/availability?hallId=${hallId}&date=${date}`),
  checkBulkAvailability: (data) => api.post('/seminar/check-bulk-availability', data),
  createBooking: (data) => api.post('/seminar/requests', data),
  getRequests: (params = {}) => api.get('/seminar/requests', { params }),
  getMyRequests: (params = {}) => api.get('/seminar/requests/my', { params }),
  getRequestById: (id) => api.get(`/seminar/requests/${id}`),
  getSeriesBookings: (seriesId) => api.get(`/seminar/series/${seriesId}`),
  getBookings: (params = {}) => api.get('/seminar/bookings', { params }),
  approve: (id) => api.put(`/seminar/requests/${id}/approve`),
  reject: (id, reason) => api.put(`/seminar/requests/${id}/reject`, { reason }),
  cancelRequest: (id, data) => api.post(`/seminar/requests/${id}/cancel`, data),
  approveCancellation: (id) => api.put(`/seminar/requests/${id}/approve-cancellation`),
  rejectCancellation: (id, reason) => api.put(`/seminar/requests/${id}/reject-cancellation`, { reason }),
  rescheduleRequest: (id, data) => api.post(`/seminar/requests/${id}/reschedule`, data),
  approveReschedule: (id) => api.put(`/seminar/requests/${id}/approve-reschedule`),
  rejectReschedule: (id, reason) => api.put(`/seminar/requests/${id}/reject-reschedule`, { reason }),
  updateHallStatus: (hallId, status) => api.put(`/seminar/halls/${hallId}/status`, typeof status === 'object' ? status : { status }),
  updateHallCondition: (hallId, data) => api.put(`/seminar/halls/${hallId}/condition`, typeof data === 'object' ? data : { status: data }),
  toggleHallStatus: (hallId) => api.patch(`/seminar/halls/${hallId}/toggle-status`),
  createHall: (data) => api.post('/seminar/halls', data),
  deleteHall: (hallId) => api.delete(`/seminar/halls/${hallId}`),
  updateHall: (hallId, data) => api.put(`/seminar/halls/${hallId}`, data),
  updateHallCcEmails: (hallId, ccEmails) => api.put(`/seminar/halls/${hallId}/cc-emails`, { ccEmails }),
  assignCoordinators: (hallId, coordinators) => api.post(`/seminar/halls/${hallId}/coordinators`, { coordinators }),
  getTechnicianBookings: () => api.get('/seminar/technician/bookings'),
  getEquipmentChecklist: (bookingId, date) => api.get(`/seminar/technician/checklist/${bookingId}`, { params: date ? { date } : {} }),
  saveEquipmentChecklist: (bookingId, date, data) => api.put(`/seminar/technician/checklist/${bookingId}`, data, { params: date ? { date } : {} }),
  getGeneratorSchedule: () => api.get('/seminar/generator/schedule'),
  getElectricianSchedule: () => api.get('/seminar/electrician/schedule'),
};

export const seminarInspectionApi = {
  getInspections: (params = {}) => api.get('/seminar/inspections', { params }),
  getInspectionById: (id) => api.get(`/seminar/inspections/${id}`),
  getInspectionByBooking: (bookingId, date) => api.get(`/seminar/inspections/by-booking/${bookingId}`, { params: date ? { date } : {} }),
  getInspectionsByBooking: (bookingId) => api.get(`/seminar/inspections/by-booking/${bookingId}/all`),
  submitPreEvent: (id, data) => api.put(`/seminar/inspections/${id}/pre-event`, data),
  submitPostEvent: (id, data) => api.put(`/seminar/inspections/${id}/post-event`, data),
  downloadPdf: (id, stage) => api.get(`/seminar/inspections/${id}/pdf`, { params: stage ? { stage } : {}, responseType: 'blob' }),
  retryDistribution: (id) => api.post(`/seminar/inspections/${id}/retry-distribution`),
};

export const adminUserApi = {
  getStats: () => api.get('/admin/users/stats'),
  getUsers: (params = {}) => api.get('/admin/users', { params }),
  getUser: (userId) => api.get(`/admin/users/${userId}`),
  registerUser: (data) => api.post('/admin/users', data),
  updateUser: (userId, data) => api.put(`/admin/users/${userId}`, data),
  toggleStatus: (userId, active) => api.patch(`/admin/users/${userId}/status`, { active }),
  resetPassword: (userId, data = {}) => api.post(`/admin/users/${userId}/reset-password`, data),
  removeUser: (userId) => api.delete(`/admin/users/${userId}`),
};

export const accommodationApi = {
  getRooms: (hostel) => api.get('/accommodation/rooms', { params: hostel ? { hostel } : {} }),
  getAllRoomsAdmin: (hostel) => api.get('/accommodation/rooms/all', { params: hostel ? { hostel } : {} }),
  createRoom: (data) => api.post('/accommodation/rooms', data),
  updateRoom: (roomId, data) => api.put(`/accommodation/rooms/${roomId}`, data),
  toggleRoomStatus: (roomId) => api.patch(`/accommodation/rooms/${roomId}/toggle-status`),
  updateRoomStatus: (roomId, status) => api.put(`/accommodation/rooms/${roomId}/status`, { status }),
  deleteRoom: (roomId) => api.delete(`/accommodation/rooms/${roomId}`),
  getRoomAvailability: (roomId, params) => api.get(`/accommodation/rooms/${roomId}/availability`, { params }),
  checkBulkAvailability: (data) => api.post('/accommodation/check-bulk-availability', data),
  createRequest: (data) => api.post('/accommodation/requests', data),
  createDualRequest: (data) => api.post('/accommodation/requests/dual', data),
  getRequests: (params = {}) => api.get('/accommodation/requests', { params }),
  getRequestById: (id) => api.get(`/accommodation/requests/${id}`),
  aoApprove: (id, remarks) => api.put(`/accommodation/requests/${id}/ao-approve`, { remarks }),
  aoDirectApprove: (id, remarks) => api.put(`/accommodation/requests/${id}/ao-direct-approve`, { remarks }),
  aoForward: (id, remarks) => api.put(`/accommodation/requests/${id}/ao-forward`, { remarks }),
  aoReject: (id, reason) => api.put(`/accommodation/requests/${id}/ao-reject`, { reason }),
  approve: (id) => api.put(`/accommodation/requests/${id}/approve`),
  reject: (id, reason) => api.put(`/accommodation/requests/${id}/reject`, { reason }),
  cancelRequest: (id, dataOrReason) => {
    const payload = typeof dataOrReason === 'string' ? { reason: dataOrReason } : (dataOrReason || { reason: 'Cancelled by user' });
    return api.post(`/accommodation/requests/${id}/cancel`, payload);
  },
  approveCancellation: (id) => api.put(`/accommodation/requests/${id}/cancel/approve`),
  rejectCancellation: (id, reason) => api.put(`/accommodation/requests/${id}/cancel/reject`, { reason }),
  rescheduleRequest: (id, data) => api.post(`/accommodation/requests/${id}/reschedule`, data),
  approveReschedule: (id) => api.put(`/accommodation/requests/${id}/reschedule/approve`),
  rejectReschedule: (id, reason) => api.put(`/accommodation/requests/${id}/reschedule/reject`, { reason }),
};

export const transportApi = {
  getVehicles: (date) => api.get('/transport/vehicles', { params: date ? { date } : {} }),
  getAllVehiclesAdmin: () => api.get('/transport/vehicles/all'),
  addVehicle: (data) => api.post('/transport/vehicles', data),
  updateVehicle: (vehicleId, data) => api.put(`/transport/vehicles/${vehicleId}`, data),
  toggleVehicleStatus: (vehicleId) => api.patch(`/transport/vehicles/${vehicleId}/toggle-status`),
  updateVehicleStatus: (vehicleId, status) => api.patch(`/transport/vehicles/${vehicleId}/status`, { status }),
  deleteVehicle: (vehicleId) => api.delete(`/transport/vehicles/${vehicleId}`),
  getTrips: (date) => api.get('/transport/trips', { params: date ? { date } : {} }),
  checkBulkAvailability: (data) => api.post('/transport/check-bulk-availability', data),
  createRequest: (data) => api.post('/transport/requests', data),
  getRequests: (params = {}) => api.get('/transport/requests', { params }),
  approve: (id) => api.put(`/transport/requests/${id}/approve`),
  reject: (id, reason) => api.put(`/transport/requests/${id}/reject`, { reason }),
};

export const stationeryApi = {
  getItems: () => api.get('/stationery/items'),
  getAllItemsAdmin: () => api.get('/stationery/items/all'),
  createItem: (data) => api.post('/stationery/items', data),
  updateItem: (itemId, data) => api.put(`/stationery/items/${itemId}`, data),
  toggleItemStatus: (itemId) => api.patch(`/stationery/items/${itemId}/toggle-active`),
  deleteItem: (itemId) => api.delete(`/stationery/items/${itemId}`),
  createRequest: (data) => api.post('/stationery/requests', data),
  getRequests: (params = {}) => api.get('/stationery/requests', { params }),
  getRequestById: (id) => api.get(`/stationery/requests/${id}`),
  markReview: (id, comments) => api.put(`/stationery/requests/${id}/review`, { comments }),
  approve: (id, comments) => api.put(`/stationery/requests/${id}/approve`, { comments }),
  markReady: (id, comments) => api.put(`/stationery/requests/${id}/ready`, { comments }),
  markCollected: (id, comments) => api.put(`/stationery/requests/${id}/collect`, { comments }),
  reject: (id, reason) => api.put(`/stationery/requests/${id}/reject`, { reason }),
  updateStatus: (id, status, comments) => api.patch(`/stationery/requests/${id}/status`, { status, comments }),
};

export const mealsApi = {
  getOptions: () => api.get('/meals/options'),
  checkBulkAvailability: (data) => api.post('/meals/check-bulk-availability', data),
  createRequest: (data) => api.post('/meals/requests', data),
  getRequests: (params = {}) => api.get('/meals/requests', { params }),
  getRequestById: (id) => api.get(`/meals/requests/${id}`),
  updateRequest: (id, data) => api.put(`/meals/requests/${id}`, data),
  approve: (id) => api.put(`/meals/requests/${id}/approve`),
  reject: (id, reason) => api.put(`/meals/requests/${id}/reject`, { reason }),
};

export const requestsApi = {
  getMyRequests: (params = {}) => api.get('/requests/my', { params }),
  getAllRequests: (params = {}) => api.get('/requests/all', { params }),
  getRequestDetails: (id) => api.get(`/requests/${id}`),
  cancelApproved: (id, reason) => api.post(`/requests/${id}/cancel`, { reason }),
  getRequestPdfBlob: (id) =>
    api.get(`/requests/${id}/pdf`, {
      responseType: 'blob',
    }),
};

export const dashboardApi = {
  getStats: () => api.get('/dashboard'),
};

export const notificationApi = {
  getAll: () => api.get('/notifications'),
  markRead: (id) => api.put(`/notifications/${id}/read`),
  markAllRead: () => api.put('/notifications/read-all'),
  clearAll: () => api.delete('/notifications'),
};

export const announcementApi = {
  getAll: () => api.get('/announcements'),
  create: (data) => api.post('/announcements', data),
};

export const pushApi = {
  getPublicKey: () => api.get('/push/public-key'),
  subscribe: (data) => api.post('/push/subscribe', data),
  unsubscribe: (data) => api.post('/push/unsubscribe', data),
  sendTest: () => api.post('/push/test'),
  registerDeviceToken: (data) => api.post('/push/device-token', data),
  unregisterDeviceToken: (token) => api.delete('/push/device-token', { data: { token } }),
};

export const reportsApi = {
  getPermissions: () => api.get('/reports/permissions'),
  getData: (filters = {}) => api.post('/reports/data', filters),
  exportPdf: (filters = {}) =>
    api.post('/reports/export/pdf', filters, {
      responseType: 'blob',
    }),
  exportExcel: (filters = {}) =>
    api.post('/reports/export/excel', filters, {
      responseType: 'blob',
    }),
};

export const resourceApi = {
  // Seminar Halls
  getHalls: () => api.get('/seminar/halls/all'),
  getActiveHalls: () => api.get('/seminar/halls/active'),
  createHall: (data) => api.post('/seminar/halls', data),
  updateHall: (hallId, data) => api.put(`/seminar/halls/${hallId}`, data),
  toggleHallStatus: (hallId) => api.patch(`/seminar/halls/${hallId}/toggle-status`),
  updateHallOperationalStatus: (hallId, status) => api.put(`/seminar/halls/${hallId}/status`, typeof status === 'object' ? status : { status }),
  updateHallCondition: (hallId, data) => api.put(`/seminar/halls/${hallId}/condition`, typeof data === 'object' ? data : { status: data }),
  deleteHall: (hallId) => api.delete(`/seminar/halls/${hallId}`),
  updateHallCcEmails: (hallId, ccEmails) => api.put(`/seminar/halls/${hallId}/cc-emails`, { ccEmails }),
  assignHallCoordinators: (hallId, coordinators) => api.post(`/seminar/halls/${hallId}/coordinators`, { coordinators }),

  // Accommodation Rooms
  getRooms: (hostel) => api.get('/accommodation/rooms/all', { params: hostel ? { hostel } : {} }),
  getActiveRooms: (hostel) => api.get('/accommodation/rooms/active', { params: hostel ? { hostel } : {} }),
  createRoom: (data) => api.post('/accommodation/rooms', data),
  updateRoom: (roomId, data) => api.put(`/accommodation/rooms/${roomId}`, data),
  toggleRoomStatus: (roomId) => api.patch(`/accommodation/rooms/${roomId}/toggle-status`),
  updateRoomOperationalStatus: (roomId, status) => api.put(`/accommodation/rooms/${roomId}/status`, { status }),
  deleteRoom: (roomId) => api.delete(`/accommodation/rooms/${roomId}`),

  // Transport Vehicles
  getVehicles: () => api.get('/transport/vehicles/all'),
  getActiveVehicles: (date) => api.get('/transport/vehicles/active', { params: date ? { date } : {} }),
  addVehicle: (data) => api.post('/transport/vehicles', data),
  updateVehicle: (vehicleId, data) => api.put(`/transport/vehicles/${vehicleId}`, data),
  toggleVehicleStatus: (vehicleId) => api.patch(`/transport/vehicles/${vehicleId}/toggle-status`),
  updateVehicleOperationalStatus: (vehicleId, status) => api.patch(`/transport/vehicles/${vehicleId}/status`, { status }),
  deleteVehicle: (vehicleId) => api.delete(`/transport/vehicles/${vehicleId}`),

  // Stationery Items
  getStationeryItems: () => api.get('/stationery/items/all'),
  getActiveStationeryItems: () => api.get('/stationery/items/active'),
  createStationeryItem: (data) => api.post('/stationery/items', data),
  updateStationeryItem: (itemId, data) => api.put(`/stationery/items/${itemId}`, data),
  toggleStationeryItemStatus: (itemId) => api.patch(`/stationery/items/${itemId}/toggle-active`),
  deleteStationeryItem: (itemId) => api.delete(`/stationery/items/${itemId}`),
};

export const electricalIssueApi = {
  createRequest: (data) => api.post('/electrical-issues', data),
  getMyRequests: () => api.get('/electrical-issues/my'),
  getAssignedRequests: (status) =>
    api.get('/electrical-issues/assigned', {
      params: status && status !== 'ALL' ? { status } : {},
    }),
  getAllRequests: (params = {}) => api.get('/electrical-issues/all', { params }),
  getRequestById: (id) => api.get(`/electrical-issues/${id}`),
  acceptRequest: (id) => api.put(`/electrical-issues/${id}/accept`),
  startRepair: (id) => api.put(`/electrical-issues/${id}/start`),
  updateRemarks: (id, remarks) => api.put(`/electrical-issues/${id}/remarks`, { remarks }),
  completeRequest: (id, resolutionRemarks) =>
    api.put(`/electrical-issues/${id}/complete`, { resolutionRemarks }),
  rejectRequest: (id, rejectionReason) =>
    api.put(`/electrical-issues/${id}/reject`, { rejectionReason }),
  reopenRequest: (id, reopenReason) =>
    api.post(`/electrical-issues/${id}/reopen`, { reopenReason }),
  reassignElectrician: (id, electricianUserId, remarks) =>
    api.put(`/electrical-issues/${id}/reassign`, { electricianUserId, remarks }),
  overrideStatus: (id, targetStatus, reason) =>
    api.put(`/electrical-issues/${id}/override-status`, { targetStatus, reason }),
  cancelRequest: (id, cancellationReason) =>
    api.put(`/electrical-issues/${id}/cancel`, { cancellationReason }),
};

export default api;
