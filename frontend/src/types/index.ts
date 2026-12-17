export type AccountStatus = 'ACTIVE' | 'SUSPENDED';
export type GroupRole = 'OWNER' | 'MEMBER';
export type SplitMethod = 'EQUAL' | 'EXACT' | 'PERCENTAGE';
export type ExpenseCategory =
  | 'FOOD'
  | 'TRAVEL'
  | 'UTILITIES'
  | 'RENT'
  | 'ENTERTAINMENT'
  | 'SHOPPING'
  | 'HEALTH'
  | 'GENERAL';
export type ExpenseStatus = 'ACTIVE' | 'REVERSED';
export type SettlementStatus = 'PENDING' | 'COMPLETED' | 'CANCELLED';
export type PaymentMethod = 'WALLET' | 'EXTERNAL';
export type TransactionStatus = 'COMPLETED' | 'FAILED' | 'REVERSED';
export type NotificationType = 'WALLET' | 'TRANSFER' | 'GROUP' | 'EXPENSE' | 'SETTLEMENT';

export interface UserProfile {
  id: number;
  fullName: string;
  username: string;
  email: string;
  status: AccountStatus;
  avatarColor: string;
  currencyPreference: string;
  walletBalance: number;
  createdAt: string;
}

export interface UserSummary {
  id: number;
  fullName: string;
  username: string;
  email: string;
  avatarColor: string;
}

export interface AuthResponse {
  token: string;
  tokenType: string;
  user: UserProfile;
}

export interface TransactionItem {
  id: number;
  referenceCode: string;
  rawType: string;
  displayCategory:
    | 'WALLET_FUNDING'
    | 'MONEY_SENT'
    | 'MONEY_RECEIVED'
    | 'SHARED_EXPENSE'
    | 'SETTLEMENT_PAYMENT';
  direction: 'CREDIT' | 'DEBIT' | 'NEUTRAL';
  amount: number;
  balanceAfterForCurrentUser: number | null;
  senderUserId: number | null;
  senderFullName: string | null;
  senderUsername: string | null;
  receiverUserId: number | null;
  receiverFullName: string | null;
  receiverUsername: string | null;
  groupId: number | null;
  groupName: string | null;
  expenseId: number | null;
  settlementId: number | null;
  description: string;
  status: TransactionStatus;
  createdAt: string;
}

export interface PagedTransactions {
  items: TransactionItem[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface WalletData {
  walletId: number;
  userId: number;
  balance: number;
  currency: string;
  totalFunded: number;
  totalIncoming: number;
  totalOutgoing: number;
  updatedAt: string;
  recentActivity: TransactionItem[];
}

export interface GroupMember {
  userId: number;
  fullName: string;
  username: string;
  email: string;
  avatarColor: string;
  role: GroupRole;
  active: boolean;
  netBalance: number;
  joinedAt: string;
}

export interface GroupSummary {
  id: number;
  name: string;
  description: string | null;
  createdByUserId: number;
  createdByName: string;
  activeMemberCount: number;
  totalExpenses: number;
  currentUserNetBalance: number;
  suggestedTransferCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface MemberBalance {
  userId: number;
  fullName: string;
  username: string;
  avatarColor: string;
  activeMember: boolean;
  netBalance: number;
  position: 'CREDITOR' | 'DEBTOR' | 'SETTLED';
}

export interface SuggestedTransfer {
  fromUserId: number;
  fromFullName: string;
  fromUsername: string;
  toUserId: number;
  toFullName: string;
  toUsername: string;
  amount: number;
}

export interface GroupDebtSummary {
  groupId: number;
  groupName: string;
  totalOwed: number;
  totalReceivable: number;
  balanceChecksum: number;
  suggestedTransferCount: number;
  allSettled: boolean;
  algorithmName: string;
  guaranteedMinimumTransfers: boolean;
  algorithmDescription: string;
  memberBalances: MemberBalance[];
  suggestedTransfers: SuggestedTransfer[];
}

export interface ExpenseParticipant {
  userId: number;
  fullName: string;
  username: string;
  avatarColor: string;
  shareAmount: number;
  sharePercentage: number | null;
}

export interface ExpenseItem {
  id: number;
  groupId: number;
  groupName: string;
  paidByUserId: number;
  paidByFullName: string;
  paidByUsername: string;
  createdByUserId: number;
  description: string;
  category: ExpenseCategory;
  totalAmount: number;
  splitMethod: SplitMethod;
  status: ExpenseStatus;
  reversedByExpenseId: number | null;
  expenseDate: string;
  createdAt: string;
  participants: ExpenseParticipant[];
}

export interface SettlementItem {
  id: number;
  groupId: number;
  groupName: string;
  payerUserId: number;
  payerFullName: string;
  payerUsername: string;
  receiverUserId: number;
  receiverFullName: string;
  receiverUsername: string;
  amount: number;
  paymentMethod: PaymentMethod;
  status: SettlementStatus;
  referenceCode: string;
  note: string | null;
  settledAt: string | null;
  createdAt: string;
}

export interface GroupDetail {
  id: number;
  name: string;
  description: string | null;
  createdByUserId: number;
  createdByName: string;
  currentUserRole: GroupRole;
  totalExpenses: number;
  members: GroupMember[];
  debtSummary: GroupDebtSummary;
  expenses: ExpenseItem[];
  settlements: SettlementItem[];
  createdAt: string;
  updatedAt: string;
}

export interface DashboardSummary {
  walletBalance: number;
  totalMoneyPaid: number;
  totalMoneyReceived: number;
  totalSharedExpenses: number;
  amountOwed: number;
  amountReceivable: number;
  activeGroupsCount: number;
  pendingSettlementsCount: number;
  recentTransactions: TransactionItem[];
  topSuggestedSettlements: SuggestedTransfer[];
}

export interface AnalyticsData {
  monthlySpending: {
    month: string;
    sharedExpenses: number;
    walletTransfersOut: number;
    incomingFunds: number;
  }[];
  categoryBreakdown: {
    category: string;
    amount: number;
    count: number;
  }[];
  groupSpendingComparison: {
    groupId: number;
    groupName: string;
    totalSpent: number;
    userShare: number;
  }[];
  paymentActivityTimeline: {
    date: string;
    inflow: number;
    outflow: number;
  }[];
}

export interface NotificationItem {
  id: number;
  title: string;
  message: string;
  type: NotificationType;
  read: boolean;
  referenceId: number | null;
  createdAt: string;
}

export interface NotificationsOverview {
  unreadCount: number;
  notifications: NotificationItem[];
}
