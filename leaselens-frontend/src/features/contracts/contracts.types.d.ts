export interface ContractsSummaryDto {
  total: number
  active: number
  expired: number
}

export interface ContractListItemDto {
  id: number
  contractCode: string
  tenantName: string | null
  contactName: string | null
  contactEmail: string | null
  propertyId: number | null
  propertyName: string | null
  units: string[]
  totalAreaSqFt: number | null
  startDate: string | null
  endDate: string | null
  durationDays: number
  remainingDays: number | null
  effectiveMonthlyRent: number | null
  indexed: boolean
  paymentHealth: string
  status: string
}

export interface ContractsPageResponseDto {
  summary: ContractsSummaryDto
  content: ContractListItemDto[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface ContractUnitDto {
  id: number
  number: string
  floor: number | null
  area: number | null
}

export interface ContractCriticalDateDto {
  type: string
  date: string
  status: string
}

export interface ContractRecentRentRollDto {
  dueDate: string
  amountDue: number | null
  amountPaid: number | null
  paymentDate: string | null
  status: string
}

export interface ContractDetailResponseDto extends ContractListItemDto {
  initialRentAmount: number | null
  securityDeposit: number | null
  unitDetails: ContractUnitDto[]
  criticalDates: ContractCriticalDateDto[]
  recentRentRoll: ContractRecentRentRollDto[]
}

export interface PropertyDto {
  id: number
  name: string
  address: string | null
  city: string | null
  propertyTypeId: number | null
  assetManagerId: number | null
  totalArea: number | null
  numberOfUnits: number | null
  createdAt: string | null
}
